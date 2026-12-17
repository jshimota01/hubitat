# Changelog

## v0.1.1-dev
- Separated the browser Console from the Docker API service.
- Removed static-file serving from the Node.js service.
- Retained existing API routes, discovery implementation, state persistence, and configuration behavior.
- Docker image no longer copies or requires a `public/` directory.
- No `.env` or runtime `data/` files are included.
