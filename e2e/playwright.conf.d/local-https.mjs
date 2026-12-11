import { execFileSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

export default ({ browser }) => {
    if (process.platform !== 'linux' || browser !== 'chromium') return {};

    // Chromium uses this NSS database when it exists, including on newer releases.
    const home = mkdtempSync(join(tmpdir(), 'coupling-chromium-'));
    process.once('exit', () => rmSync(home, { recursive: true, force: true }));
    const database = join(home, '.pki', 'nssdb');
    mkdirSync(database, { recursive: true });
    const db = ['-d', `sql:${database}`];
    execFileSync('certutil', ['-N', ...db, '--empty-password']);
    execFileSync('certutil', ['-A', ...db, '-n', 'Coupling Caddy CA', '-t', 'C,,', '-i', process.env.NODE_EXTRA_CA_CERTS]);

    return { launchOptions: { env: { ...process.env, HOME: home } } };
};
