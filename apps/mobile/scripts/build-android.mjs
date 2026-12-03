import { cpSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { spawnSync } from 'node:child_process';
import { readSiteConfig } from './site-config.mjs';

const mobile = fileURLToPath(new URL('..', import.meta.url));
const debug = !process.argv.includes('--release');
const config = readSiteConfig(path.join(mobile, 'site.json'), { debug });
const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT || path.join(homedir(), 'Android/Sdk');
const java = process.env.JAVA_HOME || (existsSync('/opt/android-studio/jbr') ? '/opt/android-studio/jbr' : '');
const env = { ...process.env, ...(java ? { JAVA_HOME: java, PATH: path.join(java, 'bin') + path.delimiter + process.env.PATH } : {}) };
const latest = directory => readdirSync(directory).sort((a,b) => a.localeCompare(b, undefined, { numeric: true })).at(-1);
if (!existsSync(path.join(sdk, 'build-tools')) || !existsSync(path.join(sdk, 'platforms'))) {
  throw new Error('Install Android SDK platforms and build-tools, then set ANDROID_HOME.');
}
const buildTools = path.join(sdk, 'build-tools', process.env.ANDROID_BUILD_TOOLS || latest(path.join(sdk, 'build-tools')));
const platform = path.join(sdk, 'platforms', process.env.ANDROID_PLATFORM || latest(path.join(sdk, 'platforms')), 'android.jar');
const work = path.join(mobile, '.build', debug ? 'android-debug' : 'android-release');
const output = path.join(mobile, 'artifacts');
rmSync(work, { recursive: true, force: true });
for (const name of ['assets', 'generated', 'classes', 'dex']) mkdirSync(path.join(work, name), { recursive: true });
mkdirSync(output, { recursive: true });
const run = (command, args, cwd = work) => {
  const result = spawnSync(command, args, { cwd, env, stdio: 'inherit' });
  if (result.error) throw result.error;
  if (result.status !== 0) throw new Error(`${path.basename(command)} failed (${result.status})`);
};
const tool = name => path.join(buildTools, name);
const jdk = name => java ? path.join(java, 'bin', name) : name;
const source = path.join(mobile, 'android/app/src/main');
let manifest = readFileSync(path.join(source, 'AndroidManifest.xml'), 'utf8');
manifest = manifest.replace('<application ', `<application android:debuggable="${debug}" `);
if (debug) manifest = manifest.replace('android:usesCleartextTraffic="false"', 'android:usesCleartextTraffic="true"');
writeFileSync(path.join(work, 'AndroidManifest.xml'), manifest);
writeFileSync(path.join(work, 'assets/site.json'), JSON.stringify(config));
run(tool('aapt2'), ['compile', '--dir', path.join(source, 'res'), '-o', path.join(work, 'resources.zip')]);
run(tool('aapt2'), ['link', '-o', path.join(work, 'resources.apk'), '-I', platform, '--manifest', path.join(work, 'AndroidManifest.xml'), '--java', path.join(work, 'generated'), '-A', path.join(work, 'assets'), '--min-sdk-version', '26', '--target-sdk-version', '36', '--version-code', '1', '--version-name', '1.0.0', path.join(work, 'resources.zip')]);
const findFiles = (directory, extension) => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory() ? findFiles(path.join(directory, entry.name), extension) : entry.name.endsWith(extension) ? [path.join(directory, entry.name)] : []);
run(jdk('javac'), ['-source', '8', '-target', '8', '-Xlint:-options', '-classpath', platform, '-d', path.join(work, 'classes'), ...findFiles(path.join(source, 'java'), '.java'), ...findFiles(path.join(work, 'generated'), '.java')]);
run(tool('d8'), ['--lib', platform, '--min-api', '26', '--output', path.join(work, 'dex'), ...findFiles(path.join(work, 'classes'), '.class')]);
cpSync(path.join(work, 'resources.apk'), path.join(work, 'unsigned.apk'));
run(jdk('jar'), ['uf', path.join(work, 'unsigned.apk'), '-C', path.join(work, 'dex'), 'classes.dex']);
const filename = `Amma-Veetu-Suvai-${debug ? 'debug' : 'release-unsigned'}.apk`;
const apk = path.join(output, filename);
run(tool('zipalign'), ['-f', '-p', '4', path.join(work, 'unsigned.apk'), apk]);
if (debug) {
  const key = path.join(mobile, '.build', 'debug.keystore');
  if (!existsSync(key)) {
    run(jdk('keytool'), ['-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android', '-alias', 'androiddebugkey', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000', '-dname', 'CN=Android Debug,O=Android,C=US']);
  }
  run(tool('apksigner'), ['sign', '--ks', key, '--ks-pass', 'pass:android', '--key-pass', 'pass:android', '--ks-key-alias', 'androiddebugkey', apk]);
  run(tool('apksigner'), ['verify', '--verbose', apk]);
}
console.log(`\nCreated ${apk}\n${debug ? 'Test build; not a store release.' : 'Unsigned release; sign with your own protected release key before installing or distributing.'}`);
if (!config.url) console.log('Enter the website address on the first-launch connection screen.');
