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

## Dashboard: dashboard.lighthousenapolifellowship.com

The admin dashboard is served at `https://dashboard.lighthousenapolifellowship.com` by the same host Nginx,
forwarding to the dashboard container (host port 8100). It calls the API at
`https://lighthousenapolifellowship.com`: a page served over HTTPS may not call a plain-HTTP API.

1. DNS (Hostinger): `A dashboard → 187.127.77.125`.
2. GitHub repository variable `DASHBOARD_API_URL` = `https://lighthousenapolifellowship.com` (baked into the
   dashboard at build time; the next deploy rebuilds it).
3. On the VPS, as root:

   ```sh
   curl -fsSL https://raw.githubusercontent.com/AlphaNtihinduka/lighthouse-fellowship/main/deploy/nginx/dashboard.lighthousenapolifellowship.com.conf \
     -o /etc/nginx/sites-available/dashboard.lighthousenapolifellowship.com
   ln -s /etc/nginx/sites-available/dashboard.lighthousenapolifellowship.com /etc/nginx/sites-enabled/
   nginx -t && systemctl reload nginx
   certbot --nginx -d dashboard.lighthousenapolifellowship.com
   ```

4. Allow the new address to call the API: in `/opt/lighthouse-fellowship/.env` set
   `CORS_ALLOWED_ORIGINS=https://dashboard.lighthousenapolifellowship.com,http://187.127.77.125:8100`
   (the second one keeps the old address working until it is retired), then
   `cd /opt/lighthouse-fellowship && docker compose up -d backend`.

Later, `http://<VPS_IP>:8100` can be closed by binding the dashboard port to `127.0.0.1` in `docker-compose.yml`
and removing it from `CORS_ALLOWED_ORIGINS`.

## Web app (PWA): lighthousenapolifellowship.com/app

The visitor app also runs in the browser, installable from the home screen (Add to Home Screen on iPhone,
Install app on Android). Every deploy builds it (`npm run build:pwa` in `mobile/`, output `mobile/dist`) and
copies it to `/opt/lighthouse-fellowship/site/app`. It calls the API on its own address (`/api/…`), so no CORS
setting is needed.

One-time Nginx setup (as root on the VPS). The site's file was already changed by certbot, so it is not
downloaded again: the snippet is added next to it, and one `include` line goes into each server block for the
site.

```sh
curl -fsSL https://raw.githubusercontent.com/AlphaNtihinduka/lighthouse-fellowship/main/deploy/nginx/lighthouse-app.conf \
  -o /etc/nginx/snippets/lighthouse-app.conf
sed -i '/server_name lighthousenapolifellowship.com www.lighthousenapolifellowship.com;/a\    include snippets/lighthouse-app.conf;' \
  /etc/nginx/sites-available/lighthousenapolifellowship.com
nginx -t
```

Only if `nginx -t` says "syntax is ok" and "test is successful":

```sh
systemctl reload nginx
```

If it fails, undo with
`sed -i '/include snippets\/lighthouse-app.conf;/d' /etc/nginx/sites-available/lighthousenapolifellowship.com`
and send the output.

Without this step the app still opens at `/app/`; only a direct link to an inner screen (`/app/note/…`) would
show "not found" on a first visit.

