# infrastructure

Everything needed to run and deploy the system that is not Java code. Commands below run from the **repository root**.

| Path | Contents |
|---|---|
| `docker/` | `docker-compose.yml` (base), `docker-compose.dev.yml`, `docker-compose.prod.yml` |
| `db/` | `postgres/init` (databases, pgvector, Quartz schema), `redis` (image, config), `axon` (unused local leftovers) |
| `nginx/` | `nginx.conf` for prod, `ssl/` (certificates, git-ignored), `html/websocket-test.html` |
| `env/` | `.env.example`, `.env.prod.example` (tracked); `.env`, `.env.prod` (git-ignored) |
| `deploy/` | `ec2.push.sh` (git-ignored), `setup-ssl.sh`, `deploy-ssl-guide.md` |
| `html/` | static demo pages (chat, WebSocket) served by the dev override on port 9999 |
| `demo-import/` | CSVs and script for the catalog bulk-import demo |
| `logs/` | runtime logs of `ai-service` (git-ignored, created by the compose bind mount) |

Service `Dockerfile`s stay in their module (`<service>/Dockerfile`); the build context is the repository root because
the build needs the parent pom and the contract modules.

## Running

```bash
# dev: source mounted, every port published, debug ports 5005-5009
cp infrastructure/env/.env.example infrastructure/env/.env
docker compose --env-file infrastructure/env/.env \
  -f infrastructure/docker/docker-compose.yml -f infrastructure/docker/docker-compose.dev.yml up

# prod: nginx + TLS in front, secrets required from the environment
docker compose --env-file infrastructure/env/.env.prod \
  -f infrastructure/docker/docker-compose.yml -f infrastructure/docker/docker-compose.prod.yml up -d --build
```

## Things that depend on the layout

- **`--env-file` is required.** Compose only auto-loads a `.env` next to the compose file, so without the flag
  `${VAR:-default}` interpolation silently falls back to its defaults (empty `VNP_*`, `DB_USER=booking`, ...). The
  `env_file:` entries of `platform-service` and `ai-service` point at `../env/.env` and work either way.
- **Project name is pinned to `be`** (`name:` in `docker-compose.yml`). Volumes (`be_pgdata`, `be_axon-*`) and the
  network derive from it; it would otherwise be the compose file's directory name and change per clone. A deployment
  that already runs under another name must pass `-p <name>` / `COMPOSE_PROJECT_NAME`, or it gets empty volumes.
- **`infrastructure/` is in `.dockerignore`**, so env files and TLS keys never enter a build context.
- **`.gitignore` has `env/`** (Python virtualenv rule); `!infrastructure/env/` re-includes this directory so the
  `*.example` templates can be tracked while the real `.env*` files stay ignored.
- **Deploying:** `deploy/ec2.push.sh` keeps repository-relative paths on the server
  (`--file=infrastructure/env/.env.prod` lands in `<dest>/infrastructure/env/`); `deploy/setup-ssl.sh` writes the
  certificate to `./infrastructure/nginx/ssl` and must be run from the repository root.
