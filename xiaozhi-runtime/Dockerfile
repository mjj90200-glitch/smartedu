FROM node:22-slim
WORKDIR /app
COPY package.json ./
RUN npm install --omit=dev
COPY src ./src
COPY profile ./profile
ENV PATH=/app/node_modules/.bin:$PATH \
    DSH_BIN=/app/node_modules/.bin/dsh \
    PORT=8090
EXPOSE 8090
USER node
CMD ["node", "src/server.mjs"]
