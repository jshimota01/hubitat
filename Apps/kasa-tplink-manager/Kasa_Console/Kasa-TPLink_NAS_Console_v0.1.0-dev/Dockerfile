FROM node:20-bookworm-slim
RUN apt-get update && apt-get install -y --no-install-recommends iputils-ping ca-certificates && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY package.json ./
COPY server.js ./
COPY public ./public
COPY config ./config
RUN mkdir -p /app/data && chmod 700 /app/data
ENV NODE_ENV=production
EXPOSE 4180
CMD ["node", "server.js"]
