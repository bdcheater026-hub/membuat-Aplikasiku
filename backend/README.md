# Backend — Cloudflare Workers API + Supabase PostgreSQL

Folder ini berisi seluruh kode **Backend Serverless** dan **Skema Database** untuk aplikasi **APLIKASIKU**.

- **URL Live**: `https://api-aplikasiku.rafli-tugas.workers.dev/`
- **Database**: Supabase PostgreSQL (`https://ozgomxaeinjfucsgviyo.supabase.co`)

---

## Struktur Folder Backend

```text
backend/
├── src/
│   └── worker.js            # Seluruh logika REST API, PBKDF2 hashing, JWT HS256, & Anti-IDOR
├── supabase/
│   └── schema.sql           # DDL 5 tabel PostgreSQL + Index + aktivasi Row Level Security (RLS)
├── wrangler.jsonc           # Konfigurasi deploy Cloudflare Workers & observability
├── package.json             # Script npm run dev / npm run deploy
└── .gitignore               # Memastikan .dev.vars & node_modules tidak ikut ke GitHub
```

---

## Daftar Endpoint API

| Method | Endpoint | Akses | Fungsi |
| :--- | :--- | :--- | :--- |
| `GET` | `/api` | Publik | Cek status server & daftar endpoint |
| `POST` | `/api/auth/register` | Publik | Daftar akun baru (cek duplikasi + hash PBKDF2 + terbit JWT) |
| `POST` | `/api/auth/login` | Publik | Login pakai email/username + verifikasi constant-time |
| `POST` | `/api/auth/refresh` | Refresh Token | Tukar Refresh Token jadi Access + Refresh Token baru (rotasi) |
| `POST` | `/api/auth/logout` | Publik / Bearer | Cabut (*revoke*) Refresh Token di tabel `sesi_refresh` |
| `GET, PATCH` | `/api/auth/profile` | Bearer Token | Ambil & perbarui nama, username, email, atau `foto_base64` |
| `POST` | `/api/auth/change-password` | Bearer Token | Verifikasi password lama, hash password baru, & cabut sesi lama |
| `GET, POST, PATCH, DELETE` | `/api/catatan` | Bearer + Pemilik | CRUD Catatan Harian & Deadline milik user aktif |
| `GET, POST, PATCH, DELETE` | `/api/pemasukan` | Bearer + Pemilik | CRUD Catatan Pemasukan (IDR) milik user aktif |
| `GET, POST, PATCH, DELETE` | `/api/pengeluaran` | Bearer + Pemilik | CRUD Catatan Pengeluaran (IDR) milik user aktif |

---

## Keamanan Secret & Database
- `SUPABASE_SECRET_KEY` dan `JWT_SECRET` **tidak pernah ditulis di file kode**; keduanya disimpan sebagai **Cloudflare Worker Secrets** (atau `.dev.vars` lokal yang di-ignore Git).
- Seluruh 5 tabel Supabase (`pengguna`, `sesi_refresh`, `catatan_harian`, `pemasukan`, `pengeluaran`) mengaktifkan **Row Level Security (RLS)** sehingga tidak bisa diakses langsung dari luar tanpa melalui backend ini.
