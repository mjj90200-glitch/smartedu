FROM node:22-slim
WORKDIR /app
COPY package.json ./
RUN npm install --omit=dev
COPY src ./src
COPY profile ./profile
ENV PORT=8090
EXPOSE 8090
CMD ["node", "src/server.mjs"]
