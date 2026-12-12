#!/usr/bin/env python3
"""Render protected configuration without shell interpolation or secret output."""
import os
from pathlib import Path
import re
import stat
import sys

OPTIONAL = {'RABBITMQ_USERNAME', 'RABBITMQ_PASSWORD'}
FIXED = {
    'DB_USERNAME': 'product_catalog_runtime',
    'DB_MIGRATION_USERNAME': 'product_catalog_migration',
    'HTTP_PORT': '8080', 'MANAGEMENT_PORT': '9000',
    'QUARKUS_MANAGEMENT_HOST': '127.0.0.1',
    'QUARKUS_HTTP_HOST': '0.0.0.0', 'QUARKUS_PROFILE': 'prod',
}


def parse(content):
    values = {}
    for line in content.split('\n'):
        if not line.strip() or line.startswith('#'):
            continue
        key, _, value = line.partition('=')
        if not re.fullmatch('[A-Z][A-Z0-9_]*', key) or key in values or '=' not in line:
            raise ValueError('Malformed or duplicate configuration entry')
        values[key] = value
    return values


def validate(values):
    for key, value in values.items():
        if (not value.strip() and key not in OPTIONAL) or 'REPLACE_WITH_' in value:
            raise ValueError('Missing production value for ' + key)
        if any(ord(c) < 32 or ord(c) == 127 for c in value):
            raise ValueError('Invalid production value for ' + key)
    for name, expected in FIXED.items():
        if values[name] != expected:
            raise ValueError('Unexpected production setting for ' + name)
    if values['DB_PASSWORD'] == values['DB_MIGRATION_PASSWORD']:
        raise ValueError('Use distinct database passwords')
    url = values['DB_REACTIVE_URL']
    if not re.fullmatch(r'postgresql://[a-zA-Z0-9][a-zA-Z0-9_-]*:5432/product_catalog_service', url):
        raise ValueError('Expected a private PostgreSQL alias and the catalog database')
    if values['DB_JDBC_URL'] != 'jdbc:' + url:
        raise ValueError('Flyway and runtime must target the same database')
    for key in ('POSTGRES_CONTAINER', 'RABBITMQ_HOST'):
        if not re.fullmatch(r'[a-zA-Z0-9][a-zA-Z0-9_-]*', values[key]):
            raise ValueError('Expected an internal name for ' + key)
    validate_services(values)


def validate_services(values):
    if not re.fullmatch(r'https?://[a-zA-Z0-9][a-zA-Z0-9_-]*(:[1-9][0-9]{0,4})?/?',
                        values['MEASUREMENT_BASE_URL']):
        raise ValueError('Expected an internal measurement URL')
    if values['OUTBOX_MODE'] not in ('disabled', 'stored-only', 'published'):
        raise ValueError('Invalid OUTBOX_MODE')
    if values['OUTBOX_MODE'] == 'published' and not all(values[k].strip() for k in OPTIONAL):
        raise ValueError('Published mode requires RabbitMQ credentials')
    if not values['RABBITMQ_PORT'].isdecimal() or not 1 <= int(values['RABBITMQ_PORT']) <= 65535:
        raise ValueError('Invalid broker port')


def private_file(path):
    meta = path.lstat()
    if not stat.S_ISREG(meta.st_mode) or meta.st_uid != os.getuid() or meta.st_mode & 0o077:
        raise ValueError('Expected a private deployment-user file')


def validate_file(path):
    private_file(path)
    values = parse(path.read_bytes().decode())
    validate(values)
    return values


def render(template, output):
    defaults = parse(template.read_text())
    values = {k: os.environ.get(k) or v for k, v in defaults.items()}
    validate(values)
    fd = os.open(output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, 'w') as stream:
        for key, value in values.items():
            stream.write(f'{key}={value}\n')


def quadlet(template, output, image, environment):
    validate_file(environment)
    if not re.fullmatch(r'ghcr\.io/astudilloalex/product-catalog-service:sha-[a-f0-9]{40}', image):
        raise ValueError('Invalid product catalog image')
    if not re.fullmatch(r'/[-a-zA-Z0-9_./]+', str(environment)):
        raise ValueError('Expected an absolute environment file path')
    content = template.read_text().replace('@@IMAGE@@', image).replace('@@ENVIRONMENT_FILE@@', str(environment))
    if '@@' in content:
        raise ValueError('Unresolved Quadlet variable')
    output.write_text(content)


if __name__ == '__main__':
    try:
        args = sys.argv[1:]
        if args[0] == '--validate':
            validate_file(Path(args[1]))
        elif args[0] == '--quadlet':
            quadlet(Path(args[1]), Path(args[2]), args[3], Path(args[4]))
        else:
            render(Path(args[0]), Path(args[1]))
    except (ValueError, KeyError, OSError, IndexError) as exc:
        sys.exit(str(exc) if type(exc) is ValueError else 'Invalid or missing deployment configuration')
