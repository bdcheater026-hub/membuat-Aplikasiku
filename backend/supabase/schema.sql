-- =====================================================================
-- schema.sql
-- Skema Database PostgreSQL di Supabase untuk aplikasi APLIKASIKU.
-- Total ada 5 tabel utama:
--   1. pengguna       -> nyimpan akun user, hash password, & foto profil
--   2. sesi_refresh   -> nyimpan hash Refresh Token buat login/logout aman
--   3. catatan_harian -> nyimpan catatan aktivitas, tugas, & deadline
--   4. pemasukan      -> nyimpan riwayat pemasukan uang (IDR)
--   5. pengeluaran    -> nyimpan riwayat pengeluaran uang (IDR)
-- =====================================================================

-- 1. Tabel Akun Pengguna
-- Catatan penting: kolom `password_hash` BUKAN password polos ya,
-- isinya hasil hash PBKDF2-HMAC-SHA256 + random salt dari backend Cloudflare Workers.
create table if not exists public.pengguna (
  id            bigint generated always as identity primary key, -- ID unik otomatis naik (1, 2, 3...)
  username      text        not null unique,                     -- username unik, nggak boleh kembar antar akun
  email         text        not null unique,                     -- email unik, dicek biar nggak duplikat waktu register
  nama          text        not null,                            -- nama lengkap user buat sapaan di dashboard
  password_hash text        not null,                            -- hasil hash password (aman kalau DB bocor)
  foto_base64   text,                                            -- foto profil hasil kompresi JPEG dalam teks Base64
  created_at    timestamptz not null default now(),              -- kapan akun dibuat
  updated_at    timestamptz not null default now()               -- kapan profil terakhir diubah
);

-- 2. Tabel Sesi Refresh Token
-- Dipakai supaya fitur "auto-refresh token" dan "logout" beneran aman.
-- Yang disimpan cuma SHA-256 hash token-nya (bukan token aslinya),
-- jadi pas user logout atau ganti password, tinggal ubah `revoked = true`.
create table if not exists public.sesi_refresh (
  id          bigint generated always as identity primary key,
  pengguna_id bigint      not null references public.pengguna(id) on delete cascade, -- kalau user dihapus, sesinya ikut kehapus
  token_hash  text        not null unique,                                           -- sidik jari SHA-256 dari refresh token
  expires_at  timestamptz not null,                                                  -- batas aktif sesi (7 hari)
  revoked     boolean     not null default false,                                    -- true kalau sudah logout / sudah dirotasi
  created_at  timestamptz not null default now()
);

-- 3. Tabel Catatan Harian & Tugas
-- Setiap baris punya `pengguna_id` sebagai kunci kepemilikan (Anti-IDOR),
-- jadi user A nggak bakal bisa lihat atau hapus catatan milik user B.
create table if not exists public.catatan_harian (
  id              bigint generated always as identity primary key,
  pengguna_id     bigint      not null references public.pengguna(id) on delete cascade,
  judul           text        not null,                       -- judul tugas atau kegiatan
  deskripsi       text        not null default '',            -- detail kegiatan (boleh kosong)
  tanggal_catatan date        not null default current_date,  -- tanggal catatan dibuat (YYYY-MM-DD)
  deadline        timestamptz,                                -- tanggal & jam deadline lengkap pakai zona waktu
  selesai         boolean     not null default false,         -- status checkbox: sudah selesai atau belum
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now()
);

-- 4. Tabel Catatan Pemasukan
-- Nominal pakai tipe `bigint` (Rupiah bulat) biar akurat dan nggak kena bug koma float.
create table if not exists public.pemasukan (
  id          bigint generated always as identity primary key,
  pengguna_id bigint      not null references public.pengguna(id) on delete cascade,
  nama        text        not null,                -- sumber pemasukan, misal: Gaji, Freelance
  nominal     bigint      not null check (nominal > 0), -- wajib lebih dari Rp 0
  kategori    text        not null,                -- kategori pemasukan
  tanggal     date        not null,                -- tanggal transaksi (YYYY-MM-DD)
  jam         text        not null,                -- jam transaksi format HH:mm
  keterangan  text        not null default '',     -- catatan tambahan (opsional)
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now()
);

-- 5. Tabel Catatan Pengeluaran
-- Strukturnya mirip pemasukan, dengan kategori khusus pengeluaran (Makanan, Transportasi, dll).
create table if not exists public.pengeluaran (
  id          bigint generated always as identity primary key,
  pengguna_id bigint      not null references public.pengguna(id) on delete cascade,
  nama        text        not null,                -- keperluan pengeluaran, misal: Makan Siang
  nominal     bigint      not null check (nominal > 0),
  kategori    text        not null,                -- Makanan dan Minuman, Transportasi, Pendidikan, dll
  tanggal     date        not null,
  jam         text        not null,
  keterangan  text        not null default '',
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now()
);

-- Index tambahan supaya query filter per user, deadline, dan tanggal tetap ngebut
create index if not exists idx_sesi_refresh_pengguna   on public.sesi_refresh(pengguna_id);
create index if not exists idx_catatan_harian_pengguna on public.catatan_harian(pengguna_id);
create index if not exists idx_catatan_harian_deadline on public.catatan_harian(pengguna_id, deadline);
create index if not exists idx_pemasukan_pengguna      on public.pemasukan(pengguna_id, tanggal desc);
create index if not exists idx_pengeluaran_pengguna    on public.pengeluaran(pengguna_id, tanggal desc);

-- =====================================================================
-- ROW LEVEL SECURITY (RLS)
-- Dengan mengaktifkan RLS tanpa policy publik, orang luar yang cuma tahu
-- URL Supabase & publishable key TIDAK BISA membaca/mengubah isi tabel.
-- Akses resmi hanya lewat backend Cloudflare Workers memakai SECRET KEY.
-- =====================================================================
alter table public.pengguna       enable row level security;
alter table public.sesi_refresh   enable row level security;
alter table public.catatan_harian enable row level security;
alter table public.pemasukan      enable row level security;
alter table public.pengeluaran    enable row level security;
