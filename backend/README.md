# Backend REST API — Suara Masyarakat Kecil

Server REST API Node.js/Express untuk menghubungkan aplikasi Android ke **MongoDB Atlas** (`suara_masyarakat_kecil.reports`).

## Menjalankan / Deploy Backend

1. Salin `.env.example` menjadi `.env` (atau atur Environment Variables di layanan hosting seperti Render, Railway, atau Cloud Run):
   - `MONGODB_URI`: connection string MongoDB Atlas Anda (gunakan password baru yang sudah dirotasi).
   - `ADMIN_PASSCODE`: kata sandi admin untuk verifikasi `POST /api/admin/login`.
2. Install dependensi dan jalankan:
   ```bash
   npm install
   npm start
   ```
3. Uji koneksi database melalui `GET /api/health`.
