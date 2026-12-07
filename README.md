# iqmalr-fifo-hub

Backend inventory untuk distributor rokok: stok masuk per batch, surat jalan ke toko, dan pengambilan barang otomatis **FIFO lintas rak** (batch tertua keluar dulu). Mendukung **beberapa gudang** (misalnya satu per kota): stok dan FIFO dihitung per gudang, stok dipindah lewat transfer dua langkah, dan operator hanya boleh menulis di gudangnya. Spring Boot 3.5, Java 21, PostgreSQL, Redis.

Satuan stok adalah **slop**. Barang bisa dimasukkan/dikeluarkan dalam `SLOP` atau `CARTON` (dikonversi lewat `slopPerCarton` produk).

## Menjalankan dengan Docker

```bash
cp .env.example .env        # lalu isi nilainya (JWT_SECRET min. 32 karakter)
docker compose up -d --build
curl localhost:8080/actuator/health   # {"status":"UP",...}
```

- Swagger UI: http://localhost:8080/swagger-ui.html (hanya aktif bila `SWAGGER_ENABLED=true`; biarkan `false` di production).
- Super admin pertama dibuat dari `SUPER_ADMIN_USERNAME` / `SUPER_ADMIN_PASSWORD` saat tabel user masih kosong. Tidak ada endpoint register publik. Setelah itu buat user lain lewat `POST /api/v1/users`.
- Container app memakai profil `prod`: tanpa data contoh, `ddl-auto=validate`, skema dikelola Flyway.
- Port Postgres dan Redis hanya di-bind ke `127.0.0.1`.

Hentikan: `docker compose stop`. Data tersimpan di volume `pgdata`.

### Environment variable

| Variable | Wajib | Keterangan |
|---|---|---|
| `DATABASE_USERNAME`, `DATABASE_PASSWORD` | ya | Kredensial PostgreSQL |
| `REDIS_PASSWORD` | ya | Password Redis |
| `JWT_SECRET` | ya | Min. 32 karakter, divalidasi saat start |
| `CORS_ALLOWED_ORIGINS` | ya | Daftar origin dipisah koma, jangan `*` |
| `SUPER_ADMIN_USERNAME`, `SUPER_ADMIN_PASSWORD` | saat DB kosong | Bila kosong dan tabel user kosong, app gagal start dengan pesan jelas |
| `JWT_EXPIRATION` | tidak | Milidetik, default 28800000 (8 jam) |
| `SWAGGER_ENABLED` | tidak | Default `false` di prod |
| `DB_HOST`, `DB_PORT`, `REDIS_HOST`, `REDIS_PORT` | tidak | Default `localhost` (compose mengisinya) |

Variable wajib yang kosong membuat `docker compose` atau aplikasi gagal start dengan pesan yang menyebut namanya.

## Pengembangan lokal

```bash
docker compose up -d postgres redis   # butuh .env
./mvnw spring-boot:run                # profil dev: data contoh + Swagger aktif
```

Profil `dev` (default) memakai default lokal (`admin` / `admin12345`, password DB dan Redis `iqmalr`) dan mengisi rak, produk, dan toko contoh (nama produk berlabel `(CONTOH)`, `slopPerCarton` 20 belum terverifikasi).

Butuh JDK 21+.

## Test

```bash
./mvnw test      # atau ./mvnw verify
```

Test integrasi memakai Testcontainers (PostgreSQL + Redis), jadi Docker harus berjalan. Mencakup auth dan role, master data, FIFO, 20 request paralel (tidak ada oversell), tidak ada deadlock pada urutan item berlawanan, FIFO per gudang, transfer antar gudang, akses per gudang, dan migrasi dari skema satu gudang.

Uji hitam-kotak terhadap app yang sedang jalan: `ADMIN_USER=... ADMIN_PASS=... scripts/e2e.sh [BASE_URL]` (butuh `curl`, `jq`, dan `SWAGGER_ENABLED=true`). Skrip ini **menulis data uji** (user, produk, rak, gudang `E2E-...`) ke database target, jadi jangan dijalankan ke data produksi. Rincian hasil: `docs/TEST_REPORT.md`.

## Contoh alur

```bash
B=http://localhost:8080/api/v1
TOKEN=$(curl -s -X POST $B/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"<SUPER_ADMIN_PASSWORD>"}' | jq -r .data.accessToken)
H="Authorization: Bearer $TOKEN"; J='Content-Type: application/json'

# master data (di profil prod buat sendiri; di dev sudah ada contoh)
PID=$(curl -s -X POST $B/products -H "$H" -H "$J" -d '{"sku":"DJR-SUPER-12","name":"Djarum Super 12","category":"Kretek Filter","slopPerCarton":20}' | jq -r .data.id)
LID=$(curl -s -X POST $B/locations -H "$H" -H "$J" -d '{"code":"A-01-01-1"}' | jq -r .data.id)
CID=$(curl -s -X POST $B/customers -H "$H" -H "$J" -d '{"code":"TK-001","name":"Toko Maju"}' | jq -r .data.id)

# stok masuk 2 karton
curl -s -X POST $B/stock/in -H "$H" -H "$J" \
  -d "{\"reference\":\"INV-1\",\"items\":[{\"productId\":\"$PID\",\"locationId\":\"$LID\",\"quantity\":2,\"unit\":\"CARTON\"}]}"

# surat jalan 15 slop: respons berisi daftar ambil (rak, jumlah, tanggal masuk)
curl -s -X POST $B/delivery-notes -H "$H" -H "$J" \
  -d "{\"customerId\":\"$CID\",\"items\":[{\"productId\":\"$PID\",\"quantity\":15,\"unit\":\"SLOP\"}]}"
```

Stok kurang: `422` berisi produk yang kurang, sisa di gudang asal (`availableSlop`), dan sisa di gudang lain (`availableElsewhereSlop`); tidak ada yang berubah.

## Beberapa gudang

Migrasi membuat satu gudang default `GDG-01` dan menaruh semua rak lama di sana. **Selama gudang aktif hanya satu, `warehouseId` boleh dikosongkan** (contoh di atas tetap jalan). Begitu gudang kedua dibuat, `warehouseId` wajib pada pembuatan rak dan surat jalan; tanpa itu `400`.

```bash
# gudang kedua dan satu raknya (kode rak unik per gudang, jadi A-01-01-1 boleh dipakai lagi)
W1=$(curl -s "$B/warehouses?q=GDG-01" -H "$H" | jq -r '.data[0].id')
W2=$(curl -s -X POST $B/warehouses -H "$H" -H "$J" -d '{"code":"GDG-02","name":"Gudang Kota B"}' | jq -r .data.id)
L2=$(curl -s -X POST $B/locations -H "$H" -H "$J" -d "{\"code\":\"A-01-01-1\",\"warehouseId\":\"$W2\"}" | jq -r .data.id)

# surat jalan dari gudang tertentu: hanya mengambil batch di gudang itu
curl -s -X POST $B/delivery-notes -H "$H" -H "$J" \
  -d "{\"customerId\":\"$CID\",\"warehouseId\":\"$W1\",\"items\":[{\"productId\":\"$PID\",\"quantity\":5,\"unit\":\"SLOP\"}]}"

# transfer langkah 1, kirim: stok keluar dari gudang asal (FIFO), respons berisi daftar ambil
TID=$(curl -s -X POST $B/stock/transfers -H "$H" -H "$J" \
  -d "{\"fromWarehouseId\":\"$W1\",\"toWarehouseId\":\"$W2\",\"items\":[{\"productId\":\"$PID\",\"quantity\":1,\"unit\":\"CARTON\"}]}" | jq -r .data.id)

# transfer langkah 2, terima: satu rak tujuan per produk, seluruh kiriman sekaligus
curl -s -X POST $B/stock/transfers/$TID/receive -H "$H" -H "$J" \
  -d "{\"items\":[{\"productId\":\"$PID\",\"locationId\":\"$L2\"}]}"

# stok per produk: total di rak, rincian per gudang, dan jumlah yang masih di jalan
curl -s "$B/stock?productId=$PID" -H "$H" | jq '.data[0] | {totalSlop, inTransitSlop, warehouses}'

# tugaskan user ke gudang (mengganti seluruh penugasan)
curl -s -X PUT $B/users/<USER_ID>/warehouses -H "$H" -H "$J" -d "{\"warehouseIds\":[\"$W2\"]}"
```

Aturan yang perlu diketahui:

- **FIFO per gudang.** Surat jalan tidak pernah mengambil stok gudang lain, walau batch di sana lebih tua.
- **Nomor dokumen per gudang:** surat jalan `SJ/<KODE_GUDANG>/YYYY/MM/NNNN`, transfer `TR/<KODE_GUDANG_ASAL>/YYYY/MM/NNNN`. Kode gudang tidak bisa diubah setelah dibuat. Surat jalan lama tetap memakai nomor lamanya (`SJ/YYYY/MM/NNNN`).
- **Stok di jalan** (transfer `SHIPPED`) bukan milik gudang mana pun dan tidak bisa masuk surat jalan. Pantau dengan `GET /stock/transfers?status=SHIPPED`; tidak ada batas waktu otomatis.
- **Batch hasil transfer mewarisi `receivedAt`** batch asalnya, jadi barang lama tetap keluar lebih dulu di gudang tujuan.
- **Tidak ada terima sebagian dan tidak ada batal transfer.** Barang kurang atau rusak: terima penuh lalu koreksi `DECREASE` dengan alasan menyebut nomor transfer. Salah kirim: terima, lalu transfer balik.
- **Rak tidak bisa pindah gudang.** Gudang yang masih punya rak aktif atau transfer di jalan tidak bisa dihapus.
- **User baru:** buatan admin gudang mewarisi gudang pembuatnya. Buatan super admin langsung ditugaskan bila gudang hanya satu; bila lebih, ia belum bisa menulis sampai ditugaskan lewat `PUT /users/{id}/warehouses`.

## Hak akses

| Fitur | Super admin | Manager | Admin gudang | Karyawan |
|---|---|---|---|---|
| Kelola user | semua | tidak | hanya karyawan | tidak |
| Ubah produk, rak, toko | ya | tidak | ya | tidak |
| Stok masuk dan surat jalan | ya | tidak | ya | ya |
| Koreksi stok | ya | ya | ya | tidak |
| Kelola gudang, tugaskan user ke gudang | ya | tidak | tidak | tidak |
| Kirim transfer antar gudang | ya | tidak | ya | tidak |
| Terima transfer | ya | tidak | ya | ya |
| Lihat semua (semua gudang) | ya | ya | ya | ya |

Admin gudang dan karyawan hanya boleh **menulis** di gudang tempat mereka ditugaskan (stok masuk, surat jalan, koreksi, rak; kirim butuh gudang asal, terima butuh gudang tujuan). Di luar itu `403`. Super admin dan manager tidak dibatasi gudang. Penugasan dicek dari database tiap request, jadi pencabutan langsung berlaku pada token yang sedang dipakai.

## Catatan operasional

- **Backdate**: `receivedAt` mundur pada stok masuk membuat batch itu langsung menjadi yang tertua (mengubah urutan FIFO secara retroaktif).
- **Token user nonaktif** tetap sah sampai kedaluwarsa (maks. `JWT_EXPIRATION`).
- **Rate limit login**: 5 gagal per IP per menit, lalu `429`. Di belakang reverse proxy, atur penanganan header forwarded supaya IP klien terbaca benar.
- **Upgrade dari versi satu gudang**: backup dulu, lalu `docker compose up -d --build`. Flyway menjalankan `V2`-`V4` saat start (gudang default `GDG-01`, tabel transfer, penugasan user). Operator yang sudah ada tetap bisa menulis di semua gudang yang ada saat upgrade. Tidak ada migrasi turun: rollback berarti restore backup dan menjalankan image lama.
- **Backup**: tugas pemilik. File `backup-*.sql` diabaikan git (berisi hash password). Contoh:
  ```bash
  docker compose exec -T postgres pg_dump -U "$DATABASE_USERNAME" iqmalr_fifo_hub_db > backup-$(date +%F).sql
  ```
- Log memuat `[requestId] [username]`; `X-Request-Id` dikembalikan di header respons.
