"""Exercise the same production templates and validators used by Actions."""
import os
from pathlib import Path
import runpy
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
APP = 'product-catalog-service'
IMAGE = 'ghcr.io/astudilloalex/' + APP + ':sha-' + 'a' * 40
ENV = {'DB_PASSWORD': 'test=aB$44!', 'DB_MIGRATION_PASSWORD': 'other-test-password'}


class DeploymentTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.output = Path(self.tmp.name) / 'private.env'
        self.render = runpy.run_path(str(ROOT / 'vps/render-env.py'))

    def generate(self, **overrides):
        with patch.dict(os.environ, {**ENV, **overrides}, clear=True):
            self.render['render'](ROOT / 'product-catalog.env.example', self.output)

    def test_defaults_and_private_quadlet(self):
        self.generate()
        self.assertEqual(0o600, self.output.stat().st_mode & 0o777)
        values = self.render['validate_file'](self.output)
        self.assertEqual('product_catalog_runtime', values['DB_USERNAME'])
        self.assertEqual('product_catalog_migration', values['DB_MIGRATION_USERNAME'])
        self.assertEqual(ENV['DB_PASSWORD'], values['DB_PASSWORD'])
        self.assertEqual('disabled', values['OUTBOX_MODE'])
        quadlet = self.output.with_suffix('.container')
        self.render['quadlet'](ROOT / 'quadlet' / (APP + '.container.template'), quadlet, IMAGE, self.output)
        content = quadlet.read_text()
        self.assertNotIn('@@', content)
        self.assertNotIn(ENV['DB_PASSWORD'], content)
        self.assertEqual(['PublishPort=127.0.0.1:8084:8080/tcp'],
                         [line for line in content.splitlines() if line.startswith('PublishPort=')])
        self.assertCountEqual([line for line in content.splitlines() if line.startswith('Network=')],
                              ['Network=internal-services.network', 'Network=postgresql.network',
                               'Network=messaging.network'])
        self.assertFalse((ROOT / 'quadlet/postgresql.network').exists())
        for expected in (IMAGE, '9000/q/health/ready',
                         'MemoryMax=256M', 'CPUQuota=50%', 'PidsLimit=128', 'ReadOnly=true'):
            self.assertIn(expected, content)

    def test_invalid_configuration_is_not_written(self):
        for overrides in [
            {'DB_PASSWORD': ''}, {'DB_MIGRATION_PASSWORD': ENV['DB_PASSWORD']},
            {'DB_PASSWORD': 'sensitive\nUNSAFE=1'}, {'DB_USERNAME': 'postgres'},
            {'DB_JDBC_URL': 'jdbc:postgresql://other:5432/product_catalog_service'},
            {'DB_REACTIVE_URL': 'postgresql://postgresql:5432/company_registry_service'},
            {'OUTBOX_MODE': 'published'}, {'MEASUREMENT_BASE_URL': 'http://example.org'},
            {'POSTGRES_CONTAINER': '--help'}]:
            with self.subTest(keys=list(overrides)), self.assertRaises(ValueError):
                self.generate(**overrides)
            self.assertFalse(self.output.exists())

    def test_reject_non_private_config(self):
        self.generate()
        self.output.chmod(0o644)
        with self.assertRaises(ValueError):
            self.render['validate_file'](self.output)

    def test_effective_configuration(self):
        verify = runpy.run_path(str(ROOT / 'vps/verify.py'))
        local = [{'HostIp': '127.0.0.1', 'HostPort': '8084'}]
        container = {'State': {'Running': True}, 'ImageName': IMAGE,
                     'NetworkSettings': {'Networks': dict.fromkeys(['postgresql', 'internal-services', 'messaging']),
                                         'Ports': {'8080/tcp': local, '9000/tcp': None}},
                     'Config': {'User': '1001:1001', 'Env': ['OUTBOX_MODE=disabled']},
                     'HostConfig': {'ReadonlyRootfs': True, 'SecurityOpt': ['no-new-privileges']}}
        check = verify['validate_inspection']
        check(container, IMAGE, 'disabled', 'postgresql')
        with self.assertRaises(ValueError):
            check(container, IMAGE, 'published', 'postgresql')
        with self.assertRaises(ValueError):
            check(container, IMAGE, 'disabled', 'systemd-postgresql')
        for ports in ({}, {'8080/tcp': [{'HostIp': '0.0.0.0', 'HostPort': '8084'}]},
                      {'8080/tcp': [{'HostIp': '127.0.0.1', 'HostPort': '8080'}]},
                      {'8080/tcp': local, '9000/tcp': local}, {'8080/tcp': local * 2}):
            container['NetworkSettings']['Ports'] = ports
            with self.subTest(ports=ports), self.assertRaises(ValueError):
                check(container, IMAGE, 'disabled', 'postgresql')


class DatabasePreflightTest(unittest.TestCase):
    def check(self, row):
        runpy.run_path(str(ROOT / 'vps/verify.py'))['validate_preflight'](row)

    def test_accepts_postgres_18_and_19(self):
        for version in ('180000', '180006', '190000'):
            self.check(version + '|t|t|t|t|t|t')

    def test_older_server_is_rejected(self):
        with self.assertRaisesRegex(ValueError, 'PostgreSQL 18'):
            self.check('170009|t|t|t|t|t|t')

    def test_each_guard_is_required_on_postgres_18(self):
        for index, reason in enumerate(('uuidv7', 'owner', 'migration CREATE', 'runtime USAGE',
                                        'runtime CREATE', 'role privileges')):
            checks = ['t'] * 6
            checks[index] = 'f'
            with self.subTest(reason=reason), self.assertRaisesRegex(ValueError, reason):
                self.check('180006|' + '|'.join(checks))

    def test_unexpected_output_is_rejected_without_echoing_it(self):
        with self.assertRaisesRegex(ValueError, '^Invalid database preflight result$'):
            self.check('unexpected-private-output')
