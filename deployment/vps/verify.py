#!/usr/bin/env python3
"""Check the existing PostgreSQL service and the effective private Podman rollout."""
import json
import os
from pathlib import Path
import runpy
import subprocess
import sys

APP = 'product-catalog-service'
# Quadlet prefixes the unit name with systemd- unless NetworkName is set.
POSTGRES_NETWORKS = {'postgresql', 'systemd-postgresql'}
HERE = Path(__file__).resolve().parent
PREFLIGHT = """
SELECT current_setting('server_version_num')::int
     , to_regprocedure('pg_catalog.uuidv7()') IS NOT NULL
     , (SELECT pg_get_userbyid(datdba) = 'product_catalog_migration'
        FROM pg_database WHERE datname = current_database())
     , has_schema_privilege('product_catalog_migration','public','CREATE')
     , has_schema_privilege('product_catalog_runtime','public','USAGE')
     , NOT has_schema_privilege('product_catalog_runtime','public','CREATE')
     , NOT EXISTS (
       SELECT FROM pg_roles r WHERE rolname IN ('product_catalog_migration','product_catalog_runtime')
       AND (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls
            OR NOT rolcanlogin OR EXISTS (SELECT FROM pg_auth_members WHERE member = r.oid)));
"""


def podman(*args, **kwargs):
    return subprocess.run(['podman', *args], text=True, capture_output=True, check=True,
                          timeout=30, **kwargs).stdout


def sql(values, prefix, statement):
    return podman('exec', '-i', '--env', 'PGPASSWORD', values['POSTGRES_CONTAINER'],
                  'psql', '-XAtq', '-v', 'ON_ERROR_STOP=1', '-h', '127.0.0.1',
                  '-U', values[prefix + '_USERNAME'], '-d', 'product_catalog_service',
                  input=statement, env={**os.environ, 'PGPASSWORD': values[prefix + '_PASSWORD']}).strip()


def postgres_network(values):
    db = json.loads(podman('container', 'inspect', values['POSTGRES_CONTAINER']))[0]
    matches = POSTGRES_NETWORKS.intersection(db['NetworkSettings']['Networks'])
    if len(matches) != 1:
        raise ValueError('Expected PostgreSQL to join exactly one shared postgresql.network')
    return matches.pop()


def validate_preflight(row):
    """Report failed checks by name without exposing database output in CI."""
    labels = ('uuidv7() availability', 'catalog database owner', 'migration CREATE permission',
              'runtime USAGE permission', 'runtime CREATE must be denied', 'role privileges or memberships')
    version, *checks = row.split('|')
    if not version.isascii() or not version.isdecimal() or len(checks) != len(labels):
        raise ValueError('Invalid database preflight result')
    failures = [label for label, result in zip(labels, checks) if result != 't']
    if int(version) < 180000:
        failures.insert(0, 'PostgreSQL 18 or newer required')
    if failures:
        raise ValueError('Database checks failed: ' + ', '.join(failures))


def preflight(values):
    podman('network', 'exists', postgres_network(values))
    validate_preflight(sql(values, 'DB_MIGRATION', PREFLIGHT))
    if sql(values, 'DB', 'SELECT current_user;') != 'product_catalog_runtime':
        raise ValueError('Runtime database login failed')


def validate_inspection(container, image, mode, db_network):
    network = container['NetworkSettings']
    if not container['State']['Running'] or container['ImageName'] != image:
        raise ValueError('Expected the current release to be running')
    expected = {'internal-services', db_network, 'messaging'}
    if set(network['Networks']) != expected:
        raise ValueError('Unexpected network membership')
    # Podman can list unbound EXPOSE ports with a null or empty binding.
    published = {port: bindings for port, bindings in (network.get('Ports') or {}).items() if bindings}
    if published != {'8080/tcp': [{'HostIp': '127.0.0.1', 'HostPort': '8084'}]}:
        raise ValueError('Only the catalog API may be published on 127.0.0.1:8084')
    config = container['Config']
    if config['User'] != '1001:1001' or 'OUTBOX_MODE=' + mode not in config['Env']:
        raise ValueError('Unexpected container user or outbox mode')
    host = container['HostConfig']
    if not host['ReadonlyRootfs'] or 'no-new-privileges' not in host['SecurityOpt'] or host.get('CapAdd'):
        raise ValueError('Container restrictions are missing')


def management(path):
    return podman('exec', APP, '/usr/bin/curl', '-fsS', '--max-time', '5',
                  'http://127.0.0.1:9000/q/' + path)


def verify(values, image):
    container = json.loads(podman('container', 'inspect', APP))[0]
    validate_inspection(container, image, values['OUTBOX_MODE'], postgres_network(values))
    sql(values, 'DB_MIGRATION', (HERE / 'grant-runtime.sql').read_text())
    for endpoint in ('live', 'ready'):
        if json.loads(management('health/' + endpoint))['status'] != 'UP':
            raise ValueError('Private health check failed')
    if '# TYPE ' not in management('metrics'):
        raise ValueError('Expected Prometheus metrics')


if __name__ == '__main__':
    try:
        config = runpy.run_path(str(HERE / 'render-env.py'))['validate_file'](Path(sys.argv[2]))
        if sys.argv[1] == '--preflight':
            preflight(config)
        elif sys.argv[1] == '--verify':
            verify(config, sys.argv[3])
        else:
            sys.exit('Expected --preflight or --verify')
    except (OSError, subprocess.SubprocessError, ValueError, KeyError, IndexError, TypeError) as error:
        # Neither podman inspect nor captured psql diagnostics belong in public Actions logs.
        sys.exit(str(error) if type(error) is ValueError else 'Private container or database check failed')
