# Kihaan secure OpenAI backend

The Android app deliberately contains no OpenAI API key. Deploy this Cloudflare Worker as the secure relay.

## Deploy

1. Create a Cloudflare account and install Wrangler (\`npm install -g wrangler\`).
2. From this directory run \`wrangler login\`.
3. Set the secret: \`wrangler secret put OPENAI_API_KEY\`.
4. Deploy: \`wrangler deploy kihaan-worker.js --name kihaan-zadalmaad\`.
5. In \`MainActivity.kt\`, replace \`https://YOUR-CLOUDFLARE-WORKER.workers.dev/chat\` with the deployed Worker URL plus \`/chat\`.
6. Build and install a new APK after the URL is configured.

Optional: set \`OPENAI_MODEL\` as a Worker variable. Default: \`gpt-4.1-mini\`.

## Important

- Never commit the OpenAI API key to GitHub or embed it in the APK.
- The Worker checks topic scope before generating an answer and refuses unrelated requests.
- Configure Cloudflare rate limiting and usage alerts before public release; this Worker does not implement per-user authentication or abuse-resistant quotas.
- Religious answers are informational and should not be presented as a personal fatwa. Verify quotations and consult a qualified scholar for consequential rulings.
