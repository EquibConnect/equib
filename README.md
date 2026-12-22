# EqubConnect — JavaFX Client-Server Ethiopian Equb Management System

An academic demonstration project built for an **Addis Ababa University (AAU) Object-Oriented Programming (OOP)** course using **Java 21**, **JavaFX**, **Maven**, **Gson**, **TCP Sockets (`ServerSocket` / `Socket`)**, **PBKDF2WithHmacSHA256**, **SHA-256**, and **SecureRandom**.

---

## 1. Quick Start Commands (No Certificates Needed!)

### Step 1: Run Unit Tests
```bash
mvn test
```

### Step 2: Start the Central Server
Open **Terminal 1**:
```bash
mvn exec:java
```
On first startup, the server listens on port **`5050`**, automatically creates `data/` and `data/payment-proofs/`, and seeds realistic Ethiopian Equb sample data (`Addis Unity Equb`, 1,000.00 ETB Monthly, Cycle 1 Round 3, 10 members, 2 prior payouts, and sample receipt images).

### Step 3: Start the JavaFX Client
Open **Terminal 2**:
```bash
mvn clean javafx:run
```
*(You can open multiple client windows simultaneously to demonstrate different roles interacting with the same central server!)*

---

## 2. Running on Another Device After `git clone`

### Same Laptop (Single Device)
```bash
git clone <YOUR_REPO_URL>
cd equib
mvn exec:java          # Terminal 1 (Server)
mvn clean javafx:run   # Terminal 2 (Client)
```

### Two Laptops on the Same Wi-Fi / LAN
1. **Server Laptop:** Find its LAN IP (`ip a` on Linux, `ipconfig` on Windows — e.g. `192.168.1.25`), allow incoming **TCP port `5050`** in the firewall, and run `mvn exec:java`.
2. **Client Laptop:** Run `mvn clean javafx:run`, type the server laptop's IP (e.g. `192.168.1.25`) and port `5050` on the Login screen, click **Test** (turns green: `Connected`), and sign in!

---

## 3. Demonstration Login Credentials

| Role | Username | Password | Allowed Actions |
| :--- | :--- | :--- | :--- |
| **Administrator** | `admin` | `Admin@123` | Register members, activate/deactivate members, configure Equb group, view audit log & integrity |
| **Treasurer** | `treasurer` | `Treasurer@123` | Review uploaded payment proofs, approve/reject payments, run payout draws, confirm payouts, view audit log |
| **Member (Paid Out in R1)** | `member1` | `Member@123` | View profile, upload proof, see payout history (already won Cycle 1) |
| **Member (Pending Proof in R3)** | `member5` | `Member@123` | View profile, see pending receipt waiting for treasurer review |
| **Member (Unpaid in R3)** | `member7` | `Member@123` | Upload JPG/JPEG/PNG/PDF payment proof for Round 3 |

*(All 10 sample members `member1`–`member10` use password `Member@123` and are stored exclusively as PBKDF2WithHmacSHA256 hashes + unique random salts in `data/accounts.json`.)*

---

## 4. Configuration Files

- **Server (`config/server.properties`):**
  - `server.host=0.0.0.0` (accepts localhost + LAN connections)
  - `server.port=5050`
  - `data.dir=data`
  - `proof.maxSizeMb=5`
- **Client (`config/client.properties`):**
  - `server.host=127.0.0.1` *(change to server laptop's LAN IP for multi-computer demo, or type it directly on the Login screen)*
  - `server.port=5050`

---

## 5. Network Protocol (Line-Delimited JSON over TCP)

No Java native object serialization is used. Every exchange sends one UTF-8 JSON line and receives one UTF-8 JSON line over a standard `Socket`:

```json
// Request
{
  "action": "SUBMIT_PROOF",
  "token": "uuid-session-token",
  "payload": {
    "roundNumber": 3,
    "fileName": "cbe_receipt.png",
    "fileDataBase64": "..."
  }
}

// Response
{
  "success": true,
  "message": "Payment proof uploaded! Status is now PENDING_APPROVAL until treasurer review.",
  "data": { ... }
}
```

**Classroom Simplifications:**
- **Plain TCP sockets** are used (TLS was removed for hassle-free classroom cloning and demos). For real-world or Internet deployment, add TLS encryption (CA-signed certificate), a public server/domain, concurrent request handling, and a relational database.
- **Sequential server:** `EqubServer` intentionally processes one request at a time (`accept()` → handle → close) so the code stays beginner-friendly without thread race conditions.

---

## 6. Build & Packaging (`jpackage` + Windows Instructions)

### Build the JAR and Dependency Folder
```bash
mvn clean package
```
This creates `target/equbconnect-1.0.0.jar` and `target/lib/`.

### Running the Packaged Server Independently
Copy `target/equbconnect-1.0.0.jar`, `target/lib/`, and `config/` to the server computer and run:
```bash
java -jar equbconnect-1.0.0.jar
```

### Creating a Desktop Client App with `jpackage` (JDK 21+)
On **Windows** (PowerShell, after `mvn clean package`):
```powershell
jpackage `
  --name EqubConnect `
  --input target `
  --main-jar equbconnect-1.0.0.jar `
  --main-class com.equbconnect.Main `
  --module-path target/lib `
  --add-modules javafx.controls,javafx.graphics,javafx.base `
  --type app-image `
  --dest dist
```
*(Use `--type exe --win-shortcut --win-menu` if WiX Toolset is installed. Copy `config/client.properties` into `dist/EqubConnect/config/`.)*

---

## 7. University Presentation & Defense Guide

### A. 60-Second Explanation
> "EqubConnect digitizes the traditional Ethiopian Equb rotating savings group using a JavaFX client-server architecture. One server laptop owns all JSON records, enforces role-based access for the Administrator, Treasurer, and Members, protects passwords with PBKDF2, detects tampering using a SHA-256 hash chain, verifies uploaded bank receipts manually, and performs fair payout draws using Java's `SecureRandom`."

### B. Where Each OOP Concept Is Used
- **Encapsulation:** Private fields with validated setters across all models (`Member`, `EqubGroup`, `Contribution`, etc.).
- **Abstraction:** `abstract class Person` and `interface PayoutPolicy`.
- **Inheritance:** `Member`, `Treasurer`, and `Administrator` extend `Person`.
- **Polymorphism:** `PayoutService` swaps `RandomPayoutPolicy` and `SequentialPayoutPolicy` through `PayoutPolicy`.
- **`Object` Overrides:** `Member` overrides `equals()` and `hashCode()` using `memberId`, and `toString()`.
- **Collections & Streams:** `ArrayList`, `HashMap`, `ObservableList`/`FilteredList`, and Streams for totals.

### C. Recommended 5-Minute Live Demo Sequence
1. **Start Server (`mvn exec:java`)** → Point out `INTEGRITY VERIFIED` and auto-seeded sample data.
2. **Start Client (`mvn clean javafx:run`)** → Point out `Connected` pill on the Login screen.
3. **Log in as `admin` (`Admin@123`)** → Show Dashboard KPIs (`Expected Pool = 1,000 × 10 = 10,000 ETB`), add a new member (`EQB-011`), try adding `EQB-011` again to prove duplicate ID rejection.
4. **Log in as `member7` (`Member@123`)** → Upload a JPG/PNG/PDF receipt with `FileChooser`, note status becomes `PENDING_APPROVAL` (not automatically `PAID`).
5. **Log in as `treasurer` (`Treasurer@123`)** → Click **Preview Proof**, approve `member7` (and `member5`'s pre-seeded receipt).
6. **Open Rotation & Payouts** → Show only eligible members appear (`EQB-001` & `EQB-002` excluded), click **Start Draw** (`SecureRandom`), then **Confirm Payout**.
7. **Live Tamper Detection Demo** → Edit one letter inside `data/members.json`, open **Audit & Security**, click **Re-verify Integrity Now** → banner turns red **`INTEGRITY WARNING`**!
# equib
