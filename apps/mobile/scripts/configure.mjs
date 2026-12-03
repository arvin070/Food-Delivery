import { writeFileSync } from 'node:fs';
import { validateSiteUrl } from './site-config.mjs';

const input = process.argv[2];
if (!input) {
  console.error('Usage: npm run mobile:configure -- https://your-website.com');
  process.exit(1);
}
const url = validateSiteUrl(input);
writeFileSync(new URL('../site.json', import.meta.url), JSON.stringify({ url }, null, 2) + '\n');
writeFileSync(new URL('../ios/AmmaVeetuSuvai/SiteConfig.json', import.meta.url), JSON.stringify({ url }, null, 2) + '\n');
console.log(`Mobile apps will connect to ${url}. Rebuild the apps to apply this setting.`);
