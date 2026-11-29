# Runtime-only image for the mittag frontend: the SPA is built beforehand.
#
#   cd frontend && pnpm install --frozen-lockfile && pnpm --filter @tichu/mittag build
#   docker build -t mittag-frontend apps/mittag
#
# Built and pushed by .github/workflows/mittag-frontend-image.yml. The build context is
# frontend/apps/mittag; its .dockerignore lets only dist/ and nginx.conf through.
FROM nginx:alpine-slim
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY dist/ /usr/share/nginx/html/
EXPOSE 80
# 127.0.0.1, not localhost: busybox resolves localhost to ::1 first and nginx listens on IPv4.
# --start-interval probes every 2s while starting, so the container turns healthy at once.
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --start-interval=2s --retries=3 \
  CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
