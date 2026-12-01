# Website and HTTPS API on lighthousenapolifellowship.com

`https://lighthousenapolifellowship.com` serves:

* `/` — the static website in `site/` (home, privacy policy, support, tester form);
* `/api/…` — the backend (container port 8081, host port 8099), same origin as the site.

The shared VPS already runs the Ubuntu **host Nginx** on ports 80 and 443 (other apps, Let's Encrypt
certificates via certbot). Our domain is one more `server` block there; nothing else on the VPS changes.

DNS (Hostinger): `A @ → 187.127.77.125`, `CNAME www → lighthousenapolifellowship.com`.

## How the files get there

Every deploy (`.github/workflows/deploy.yml`) copies `site/` to `/opt/lighthouse-fellowship/site`. A website
change is a normal PR: merge, and the next deploy publishes it.

## One-time setup (as root on the VPS)

```sh
# 1. Our server block (from the repo)
curl -fsSL https://raw.githubusercontent.com/AlphaNtihinduka/lighthouse-fellowship/main/deploy/nginx/lighthousenapolifellowship.com.conf \
  -o /etc/nginx/sites-available/lighthousenapolifellowship.com
ln -s /etc/nginx/sites-available/lighthousenapolifellowship.com /etc/nginx/sites-enabled/

# 2. Check, then reload (nginx -t must say "syntax is ok" and "test is successful";
#    if not, remove the link again and nothing else is affected)
nginx -t && systemctl reload nginx

# 3. HTTPS certificate (certbot edits our file only; answer "redirect" if asked)
certbot --nginx -d lighthousenapolifellowship.com -d www.lighthousenapolifellowship.com

# 4. The backend must trust the client IP that Nginx passes on
grep RATE_LIMIT_TRUST_FORWARDED_HEADERS /opt/lighthouse-fellowship/.env
#    If it says =false, change it to =true (nano), then:
cd /opt/lighthouse-fellowship && docker compose up -d backend
```

Check: `https://lighthousenapolifellowship.com` shows the site with a padlock, and
`https://lighthousenapolifellowship.com/api/notes` returns JSON.

Certificates renew automatically (certbot's timer, already running for the other apps).

## Notes

* Rate limits: Nginx overwrites `X-Real-IP`/`X-Forwarded-For` with the real client address. The backend
  trusts them only from private/loopback peers (Nginx on the same machine), so callers of the direct
  `:8099` port cannot forge them.
* The direct `http://<VPS_IP>:8099` API stays open for the test APKs until store builds use
  `https://lighthousenapolifellowship.com` (then the port can be bound to 127.0.0.1).
