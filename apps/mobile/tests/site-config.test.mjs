import { test } from 'node:test';
import assert from 'node:assert/strict';
import { validateSiteUrl } from '../scripts/site-config.mjs';

test('normalizes a secure origin', () => {
  assert.equal(validateSiteUrl('https://meals.example.org/'), 'https://meals.example.org');
});
test('release configuration rejects empty, insecure, local, or credential-bearing URLs', () => {
  for (const value of ['', 'http://meals.example.org', 'https://localhost', 'https://192.168.1.2', 'https://a:b@example.org', 'https://example.org/login', 'https://example.org?token=secret', 'javascript:alert(1)', 'https://example.org#login']) {
    assert.throws(() => validateSiteUrl(value), value);
  }
});
test('debug permits a private HTTP server but never arbitrary cleartext origins', () => {
  assert.equal(validateSiteUrl('http://192.168.1.8:3000', { allowDevelopment: true }), 'http://192.168.1.8:3000');
  assert.equal(validateSiteUrl('', { allowEmpty: true }), '');
  assert.throws(() => validateSiteUrl('http://example.org', { allowDevelopment: true }));
});
