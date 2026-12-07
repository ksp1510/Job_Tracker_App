# Hosting the backend on a Raspberry Pi

The Spring Boot backend runs on a Raspberry Pi 4 (4 GB) at home, in Docker. Visitors reach it at `https://api.careertrackr.dev` through a **Cloudflare Tunnel**, and the data stays in **MongoDB Atlas**.

```
Browser ──HTTPS──▶ Cloudflare (api.careertrackr.dev) ──tunnel──▶ Pi: cloudflared ──▶ backend :8080 ──▶ MongoDB Atlas
```

- **No ports are opened on your router.** The Pi connects out to Cloudflare, so this works even if your ISP shares your public IP. Your home IP isn't revealed.
- **MongoDB doesn't run on the Pi.** Current versions need a Pi 5.
- The backend uses about 400 MB of memory; Docker caps it at 1.5 GB.
- Reminders run every minute, so the Pi must stay on.

## 1. Prepare the Pi

1. With **Raspberry Pi Imager**, write **Raspberry Pi OS Lite (64-bit)**. Boot from a **USB SSD** if you can; SD cards wear out under constant writes.

   In the Imager settings:
   - set a hostname (`jobtracker`);
   - set a user and password;
   - enable SSH **with your public key only**.
2. Boot, then from your laptop: `ssh <user>@jobtracker.local`
3. Update, and turn on automatic security updates:

   ```bash
   sudo apt update && sudo apt full-upgrade -y
   sudo apt install -y unattended-upgrades git
   sudo dpkg-reconfigure -plow unattended-upgrades
   ```
4. Install Docker:

   ```bash
   curl -fsSL https://get.docker.com | sh
   sudo usermod -aG docker $USER && newgrp docker
   ```
5. Optional but recommended: a small UPS for the Pi and router, so short power cuts don't take the API down.

## 2. Atlas

1. In Atlas, use the Job Tracker's project, or create one.
2. **Database Access:** a user with `readWrite` on the Job Tracker database only. Use this user's connection string for `MONGODB_URI`.
3. **Network Access:** add the Pi's public IP. On the Pi, `curl https://checkip.amazonaws.com` shows it.

**If your home IP changes,** the backend loses database access until the list is updated. `atlas-ip-sync.sh` does that automatically:

1. In Atlas, go to Project → Access Manager → API Keys and create a key with only the role **Project Network Access Manager**.
2. Leave the key's own API access list empty, unless your Atlas organization requires one. A list there would block the key whenever your IP changes, which is exactly when the script needs it. The key can only edit this project's network list.
3. Then:

   ```bash
   cd ~/Job_Tracker_App/deploy/pi
   cp atlas-sync.env.example atlas-sync.env && chmod 600 atlas-sync.env && nano atlas-sync.env
   ./atlas-ip-sync.sh            # first run records the current IP
   (crontab -l 2>/dev/null; echo "*/10 * * * * $HOME/Job_Tracker_App/deploy/pi/atlas-ip-sync.sh >> $HOME/atlas-ip-sync.log 2>&1") | crontab -
   ```

## 3. Cloudflare Tunnel

1. In Cloudflare, go to Zero Trust → **Networks → Tunnels → Create a tunnel**. Choose **Cloudflared** and name it `jobtracker-pi`.
2. Skip the install commands, but copy the **token**: the long value after `--token`.
3. Under **Public Hostname**, add:
   - **Subdomain** `api`, **Domain** `careertrackr.dev`
   - **Service:** `HTTP`, URL `backend:8080`

Cloudflare creates the DNS record and the HTTPS certificate.

## 4. Configure and start

```bash
git clone https://github.com/ksp1510/Job_Tracker_App.git ~/Job_Tracker_App
cd ~/Job_Tracker_App/deploy/pi
cp .env.example .env && chmod 600 .env
nano .env          # fill in every value; the tunnel token goes in CLOUDFLARE_TUNNEL_TOKEN
docker compose up -d --build
```

- **The first build takes 10–20 minutes on a Pi 4,** because Maven downloads and compiles everything. Later builds are faster.
- The tunnel starts once the backend reports healthy, which can take up to 3 minutes after the build.

**Check that it's running:**

```bash
docker compose ps                       # both "running", backend "healthy"
curl -s https://api.careertrackr.dev/actuator/health    # {"status":"UP"}
```

Then point the frontend's `NEXT_PUBLIC_API_URL` at `https://api.careertrackr.dev`. Also put the site's address in `CORS_ALLOWED_ORIGINS` and `FRONTEND_URL` (used for links in reminder emails) in `.env`, and run `docker compose up -d` again.

The policy pages (Terms, Privacy, Refunds, Contact) show who runs the site. Set these on the frontend (Vercel → Settings → Environment Variables), then redeploy:

| Variable | Example | Shown as |
| --- | --- | --- |
| `NEXT_PUBLIC_LEGAL_NAME` | your full name, as on your Razorpay KYC | the operator and grievance officer |
| `NEXT_PUBLIC_LEGAL_PLACE` | `Ahmedabad, Gujarat` | jurisdiction in the Terms, and on Contact |
| `NEXT_PUBLIC_SUPPORT_EMAIL` | `support@careertrackr.dev` (the default) | the contact address everywhere |

Without them the pages say "the operator of CareerTrackr" and "the courts of India".

## Everyday operations

| Task | Command (in `deploy/pi`) |
| --- | --- |
| Logs | `docker compose logs -f backend` |
| Update to the latest code | `git pull && docker compose up -d --build` |
| Restart | `docker compose restart backend` |
| Stop | `docker compose down` |
| Change a setting | edit `.env`, then `docker compose up -d` |

- **After a reboot or power cut,** both containers start by themselves.
- **Send a test email** once it's running; see `EMAIL_SETUP.md`.

## Security notes

- `.env` and `atlas-sync.env` hold secrets. Keep them `chmod 600` and never commit them; both are git-ignored.
- The Pi publishes no ports. SSH works only on your home network; don't forward it on the router.
- The sign-in rate limit uses Cloudflare's `CF-Connecting-IP`, which visitors can't fake.
- **Atlas M0 has no automatic backups.** Run a regular `mongodump` from your laptop.
