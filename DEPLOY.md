# Deploying Tunisian Rami (play with friends)

The app builds into **one runnable JAR**: Spring Boot serves the Angular UI, the
REST API, and the WebSocket on a single port. So "deploying" = run that JAR
somewhere your friends can reach, over HTTPS.

> Heads-up: game state is **in memory**. Restarting the server clears all rooms,
> and you must run a **single instance** (no horizontal scaling). That's fine for
> playing with friends.

---

## 1. Build the JAR

From the repo root (Windows PowerShell):

```powershell
./build.ps1
```

This builds the Angular app, bundles it into the backend, and produces
`backend/target/tunisian-rami-backend-0.1.0-SNAPSHOT.jar`.

Run it locally to check:

```powershell
java -jar backend/target/tunisian-rami-backend-0.1.0-SNAPSHOT.jar
# open http://localhost:8080
```

---

## 2A. Quick & free — play today via a tunnel

Keeps the server on **your PC** and exposes it with a temporary public HTTPS URL.
Best for a one-off game night. Your PC must stay on while you play.

1. Start the app: `java -jar backend/target/...jar` (leave it running).
2. In another terminal, start a tunnel to port 8080:

   **Cloudflare Tunnel** (no account needed):
   ```powershell
   # one-time install
   scoop install cloudflared
   # run
   cloudflared tunnel --url http://localhost:8080
   ```
   It prints a URL like `https://random-words.trycloudflare.com`.

   **or ngrok** (free account):
   ```powershell
   scoop install ngrok
   ngrok config add-authtoken <your-token>
   ngrok http 8080
   ```

3. Share that `https://…` URL with your friends. They open it, create/join a
   room, and play. WebSockets work over the tunnel automatically (the client
   uses `wss://` on HTTPS).

---

## 2B. Production — no credit card (Render or Koyeb)

Both have a real free tier with **no credit card** — you sign up with GitHub.
Both build the included `Dockerfile`, give HTTPS, and support WebSockets. You'll
need the code on **GitHub** first (a free GitHub account, also no card):

```powershell
# from the repo root, one time
git init
git add .
git commit -m "Tunisian Rami"
# create an empty repo on github.com, then:
git remote add origin https://github.com/<you>/tunisian-rami.git
git push -u origin main
```

### Render  (easiest; free instances **sleep** when idle)
1. Sign up at [render.com](https://render.com) with **GitHub** (no card).
2. **New → Blueprint**, pick your repo — Render reads `render.yaml`
   (Docker, Frankfurt region, `/healthz` check) and creates the service.
3. Wait for the build (~3-5 min). Your game is at
   `https://tunisian-rami.onrender.com` (or the name shown).
4. Free services **sleep after ~15 min idle**; the first visitor waits ~30-60s
   while it wakes, then it's fast. A sleep/restart clears live rooms.

### Koyeb  (free tier does **not** sleep — better for a game)
1. Sign up at [koyeb.com](https://www.koyeb.com) with **GitHub** (no card).
2. **Create Web Service → GitHub**, pick your repo.
3. Builder: **Dockerfile**. Region: **Frankfurt** (`fra`). Instance: **Free**.
4. Health check path: `/healthz`. Port: leave default (the app reads `$PORT`).
5. Deploy → your game is at `https://<app>-<org>.koyeb.app`.
   The free nano instance stays awake, so there's no cold-start wait.

> Either way: it's a **single instance with in-memory state** — perfect for
> friends. A redeploy/restart clears rooms; just start a new one.

---

## 2D. Production — Fly.io (needs a credit card)

Always-on, HTTPS, a region near your players (`cdg` / Paris is set for
Tunisia / North Africa), and great WebSocket support. The included `fly.toml`
and `Dockerfile` do the work.

> The app holds game state **in memory**, so it must run as a **single machine**.
> The config keeps it always-on and at 1 instance. Don't scale past 1 (players on
> different machines wouldn't share rooms).

### One-time setup
1. Install the CLI:
   ```powershell
   scoop install flyctl        # or: iwr https://fly.io/install.ps1 -useb | iex
   ```
2. Sign up / log in:
   ```powershell
   fly auth signup     # or: fly auth login
   ```

### Deploy
From the repo root:
```powershell
# First time: registers the app. Pick a unique name if "tunisian-rami" is taken.
# Say NO if it offers to tweak settings / add a database — fly.toml is ready.
fly launch --copy-config --no-deploy --region cdg

# make sure it stays a single instance (in-memory state)
fly scale count 1

# build + ship it (uses the Dockerfile)
fly deploy
```
When it finishes, your game is at `https://<app-name>.fly.dev` — share that with
your friends.

### Day-to-day
```powershell
fly deploy          # ship new changes
fly logs            # tail server logs
fly status          # machine / health
fly apps open       # open the URL in a browser
```

The free allowance covers a small always-on `shared-cpu-1x` / 512 MB machine,
which is plenty for friends. A restart (deploy/crash) clears live rooms — just
start a new one.

---

## 2C. OVH VPS (or any Linux server with Docker)

OVH doesn't have a one-click app platform — you use a **VPS** (a Linux server).
This gives you a stable always-on box with full control. The included
`docker-compose.yml` + `Caddyfile` run the app **and** automatic HTTPS in one
command.

### What you need
- An **OVH VPS** running Ubuntu 22.04/24.04 (the small plan is fine; **≥ 2 GB
  RAM**, 4 GB is comfier for the in-server build).
- A **domain** pointing at the VPS's public IP. No domain? Get a **free** one in
  2 minutes at [duckdns.org](https://www.duckdns.org) (e.g. `myrami.duckdns.org`)
  and set its IP to your VPS.
- Your code on **GitHub** (so you can `git clone` it on the server).

### Steps (run on the VPS over SSH)
```bash
# 1) install Docker
curl -fsSL https://get.docker.com | sh

# 2) get the code
git clone https://github.com/<you>/tunisian-rami.git
cd tunisian-rami

# 3) put your domain in the Caddyfile (replace rami.example.com)
nano Caddyfile        # change the domain line, save

# 4) build + run (HTTPS is automatic via Caddy + Let's Encrypt)
docker compose up -d --build
```
Open `https://<your-domain>` — that's your game. Share it with friends.

Useful commands:
```bash
docker compose logs -f app     # watch the server log
docker compose up -d --build   # redeploy after pulling new code
docker compose restart         # restart
```

> The in-server build runs Node + Maven inside Docker; on a 2 GB VPS that can be
> tight. If `docker compose up --build` is killed (OOM), add 2 GB of swap first:
> ```bash
> sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
> sudo mkswap /swapfile && sudo swapon /swapfile
> ```

### No domain / just testing?
You can skip Caddy and run plain HTTP on the IP (the client falls back to
`ws://` automatically on non-HTTPS pages):
```bash
docker build -t rami .
docker run -d -p 80:8080 --restart unless-stopped rami
# then open  http://<your-VPS-IP>
```
Works for a quick game, but it's unencrypted and shows "not secure" — use the
Caddy + domain path above for anything real.

---

## 2D. Other clouds

Gives a stable URL that's always up. A `Dockerfile` (multi-stage: builds the
frontend + backend into one image) is included, which most platforms accept.

### Render (free tier, simplest)
1. Push this repo to GitHub.
2. On [render.com](https://render.com): **New → Web Service** → connect the repo.
3. Render detects the `Dockerfile`. Leave the build/start as default.
4. It injects `$PORT`; the app already reads it. Deploy.
5. Use the `https://your-app.onrender.com` URL with friends.
   (Free instances sleep when idle and take ~30s to wake — fine for casual play.)

### Railway / Fly.io
- **Railway**: New Project → Deploy from GitHub repo → it builds the `Dockerfile`
  and assigns a public URL.
- **Fly.io**: `fly launch` (detects the Dockerfile) → `fly deploy`.

### Any VPS (DigitalOcean, Hetzner, EC2, …)
```bash
# on the server (Docker installed)
git clone <your-repo> && cd tunisian-rami
docker build -t rami .
docker run -d -p 80:8080 --restart unless-stopped rami
```
Point a domain at it and put it behind HTTPS (e.g. Caddy or a reverse proxy) so
the browser can use `wss://`.

---

## Notes
- **HTTPS is required** for friends on the internet — the WebSocket uses `wss://`
  which only works on `https://` pages. Tunnels and the cloud platforms above all
  provide HTTPS automatically.
- **State resets on restart.** If the server restarts mid-game, create a new room.
- The bundled JAR needs only a **Java 21 runtime** to run (`java -jar …`).
