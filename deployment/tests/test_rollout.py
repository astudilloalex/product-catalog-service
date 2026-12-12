"""Run the real deploy.sh transaction with disposable systemd and Podman doubles."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
APP = 'product-catalog-service'
IMAGE = 'ghcr.io/astudilloalex/' + APP + ':sha-' + 'a' * 40

PODMAN = r"""#!/usr/bin/env bash
echo "$1" >> "$HOME/actions"
case "$1" in
    network) [[ "$3" != "$MISSING" ]] ;;
    pull) [[ "$FAIL" != pull ]] ;;
    container)
        if [[ "$3" == postgresql ]]; then
            printf '[{"NetworkSettings":{"Networks":{"%s":{},"other-db":{}}}}]\n' "$DB_NETWORK"
        else
            printf '[{"ImageName":"IMAGE_TAG","State":{"Running":true},
              "NetworkSettings":{"Networks":{"internal-services":{},"%s":{},"messaging":{}},
                "Ports":{"8080/tcp":[{"HostIp":"127.0.0.1","HostPort":"8084"}]}},
              "Config":{"User":"1001:1001","Env":["OUTBOX_MODE=disabled"]},
              "HostConfig":{"SecurityOpt":["no-new-privileges"],"ReadonlyRootfs":true}}]\n' "$DB_NETWORK"
        fi ;;
    exec)
        case "$*" in
            *psql*)
                cat >/dev/null
                [[ "$FAIL" != postgres ]] || exit 1
                if [[ "$*" == *product_catalog_runtime* ]]; then echo product_catalog_runtime; else echo '180006|t|t|t|t|t|t'; fi ;;
            *metrics*) [[ "$FAIL" != metrics ]] && echo '# TYPE test gauge' ;;
            *) echo '{"status":"UP"}' ;;
        esac ;;
    *) exit 1 ;;
esac
""".replace('IMAGE_TAG', IMAGE)

SYSTEMCTL = """#!/usr/bin/env bash
echo "$2" >> "$HOME/actions"
if [[ "$2" == restart && "$FAIL" == restart && ! -e "$HOME/failed" ]]; then
    touch "$HOME/failed"
    exit 1
fi
"""


class RolloutTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.home = Path(tmp.name)
        self.stage = self.home / 'stage'
        self.stage.mkdir()
        for file in [ROOT / 'quadlet' / (APP + '.container.template'), ROOT / 'vps/render-env.py',
                     ROOT / 'vps/verify.py', ROOT / 'database/grant-runtime.sql']:
            shutil.copy(file, self.stage)
        for name, script in [('podman', PODMAN), ('systemctl', SYSTEMCTL)]:
            path = self.home / name
            path.write_text(script)
            path.chmod(0o700)
        self.env = self.home / 'env/catalog.env'
        self.unit = self.home / '.config/containers/systemd' / (APP + '.container')
        self.incoming = self.stage / 'catalog.env'
        self.render(self.incoming, 'new-runtime')

    def render(self, output, password):
        output.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(['python3', ROOT / 'vps/render-env.py', ROOT / 'product-catalog.env.example', output],
                       env={'PATH': os.environ['PATH'], 'DB_PASSWORD': password,
                            'DB_MIGRATION_PASSWORD': 'migration-test'}, check=True)

    def deploy(self, fail='', missing='', db_network='postgresql', expect_failure=False):
        result = subprocess.run(['bash', ROOT / 'vps/deploy.sh', IMAGE, self.stage, self.incoming],
                                text=True, capture_output=True, timeout=15,
                                env={'PATH': str(self.home) + ':' + os.environ['PATH'], 'HOME': str(self.home),
                                     'DEPLOYMENT_ENVIRONMENT_FILE': str(self.env), 'FAIL': fail,
                                     'MISSING': missing, 'DB_NETWORK': db_network, 'TMPDIR': str(self.home)})
        self.assertNotIn('new-runtime', result.stdout + result.stderr)
        self.assertEqual(1 if fail or missing or expect_failure else 0, result.returncode, result.stderr)
        return (self.home / 'actions').read_text().splitlines()

    def test_first_install(self):
        actions = self.deploy()
        self.assertLess(actions.index('pull'), actions.index('restart'))
        self.assertEqual(self.incoming.read_bytes(), self.env.read_bytes())
        self.assertEqual(self.env.stat().st_mode & 0o777, 0o600)
        self.assertIn(IMAGE, self.unit.read_text())

    def test_network_failure_precedes_pull(self):
        self.assertNotIn('pull', self.deploy(missing='postgresql'))

    def test_default_quadlet_network_name(self):
        self.assertIn('restart', self.deploy(db_network='systemd-postgresql'))

    def test_postgres_outside_shared_network_prevents_pull(self):
        self.assertNotIn('pull', self.deploy(db_network='unrelated', expect_failure=True))

    def test_database_failure_precedes_restart(self):
        self.assertNotIn('restart', self.deploy('postgres'))

    def test_pull_failure_precedes_restart(self):
        self.assertNotIn('restart', self.deploy('pull'))

    def test_first_install_failure_removes_new_files(self):
        self.deploy('metrics')
        self.assertFalse(self.env.exists())
        self.assertFalse(self.unit.exists())

    def test_startup_and_verification_failure_restore_previous_release(self):
        self.render(self.env, 'old-runtime')
        self.unit.parent.mkdir(parents=True)
        self.unit.write_text('previous release')
        before = self.env.read_bytes()
        for failure in ('restart', 'metrics'):
            with self.subTest(failure=failure):
                actions = self.deploy(failure)
                self.assertEqual(['stop', 'daemon-reload', 'restart', 'exec'], actions[-4:])
                self.assertEqual('previous release', self.unit.read_text())
                self.assertEqual(before, self.env.read_bytes())
