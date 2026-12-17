FROM node:26.13.1-alpine
WORKDIR /app

COPY package*.json ./
RUN npm install --omit=dev --no-audit --no-fund

COPY . .

EXPOSE 4000 4001 4002
CMD ["sh", "/app/start.sh"]
