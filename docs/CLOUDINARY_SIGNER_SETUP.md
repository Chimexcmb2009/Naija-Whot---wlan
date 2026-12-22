# Cloudinary Free-Plan Signed Upload Setup (Zero Billing)

Naija Whot Unleashed **never** stores `CLOUDINARY_API_SECRET` or any private credentials inside the Android APK.

## How it works
1. Create a free Cloudinary account (no credit card required for the Free plan).
2. Deploy a tiny free HTTPS signing endpoint (e.g., Cloudflare Worker Free Tier, Vercel Hobby, or Render Free) that holds `CLOUDINARY_API_SECRET` **only on the server**.
3. The Android app saves your cropped profile photo locally first (works 100% offline & over Local Wi-Fi Hotspot). When online, it calls your signing endpoint, receives a short-lived signature, and uploads directly to Cloudinary.
4. Put ONLY the **public** values in `app/src/main/res/values/cloudinary_config.xml`:
   - `cloudinary_cloud_name` (your public cloud name)
   - `cloudinary_signing_endpoint` (HTTPS URL of your signing endpoint)
   - Optional fallback: `cloudinary_unsigned_upload_preset` (only if you intentionally create an unsigned upload preset in Cloudinary restricted to JPEG/PNG, max 500 KB, single folder `naija_whot/avatars`).

## Minimal Node.js / Express Signing Endpoint Example
Keep these environment variables **only on your server**:
- `CLOUDINARY_CLOUD_NAME`
- `CLOUDINARY_API_KEY`
- `CLOUDINARY_API_SECRET`

```js
import crypto from "node:crypto";
import express from "express";

const app = express();
app.use(express.json());

app.post("/sign-upload", (req, res) => {
  // Optional: verify req.headers.authorization Firebase ID token before signing.
  const folder = "naija_whot/avatars";
  const rawPublicId = String(req.body?.public_id || "player").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48);
  const timestamp = Math.floor(Date.now() / 1000);

  const paramsToSign = `folder=${folder}&public_id=${rawPublicId}&timestamp=${timestamp}`;
  const signature = crypto
    .createHash("sha1")
    .update(paramsToSign + process.env.CLOUDINARY_API_SECRET)
    .digest("hex");

  res.json({
    signature,
    timestamp: String(timestamp),
    api_key: process.env.CLOUDINARY_API_KEY,
    cloud_name: process.env.CLOUDINARY_CLOUD_NAME,
    folder,
    public_id: rawPublicId
  });
});

app.listen(process.env.PORT || 3000);
```

## Security Notes
- Never commit `.env` or paste `CLOUDINARY_API_SECRET` into Android resources, `BuildConfig`, or Kotlin source files.
- If `cloudinary_config.xml` values remain empty, the app still works completely offline and syncs local/cached avatars in Local Wi-Fi multiplayer with zero errors.
