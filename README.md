# Campus Lost and Found System (CSE/BIL343)

Maven + JDK 21 + JavaFX 21 client-server application implementing the **Campus Lost and Found System**.

## Architecture & Rubric Mapping

### 1. Object-Oriented Programming (`model/` & `exception/`)
- **Interface:** `Reportable` (`getId`, `getReporter`, `getReportedAt`, `getReportType`, `getReportSummary`, `validateReport`)
- **Abstract Class:** `Item` (implements `Reportable`, `Serializable`; defines abstract `getSpecificDetails()`)
- **Inheritance & Polymorphism:** `LostItem` and `FoundItem` extend `Item` with subclass-specific fields (`lastSeenTime`, `rewardNote` vs `storageLocation`, `handedToSecurity`, `secretQuestion`)
- **Domain Entities & Enums:** `User`, `UserAccount`, `OwnershipClaim`, `UserRole` (`STUDENT`, `ADMIN`), `ItemCategory`, `ItemStatus` (`LOST`, `FOUND`, `READY_FOR_PICKUP`, `RETURNED`), `ClaimStatus` (`PENDING`, `APPROVED`, `REJECTED`)
- **Custom Exceptions & Validation:** `InvalidItemDataException`, `ItemNotFoundException`, `InvalidClaimException`, `UnauthorizedActionException`

### 2. Graphical User Interface (`ui/` & `resources/.../*.fxml`)
Multiple JavaFX screens with CSS styling (`styles.css`):
1. `login-view.fxml` (`LoginController`) — Student login and admin login tabs; the server checks the password
2. `dashboard-view.fxml` (`DashboardController`) — Item list with search and status filter. Students see only what is lost or found; the admin also sees the details, the waiting requests, the status change and the delete button
3. `report-item-view.fxml` (`ReportItemController`) — Report `LostItem` or register `FoundItem` with dynamic polymorphic fields
4. `claim-view.fxml` (`ClaimController`) — Students describe the item in a request; the admin compares it with the item and approves (item becomes `READY_FOR_PICKUP`) or rejects it, and enters the item ID told by that student (item becomes `RETURNED`)
5. `analytics-view.fxml` (`AnalyticsController`) — Data visualization (`PieChart` by status, `BarChart` by category)

### 3. Networking (`network/`)
- TCP Client-Server architecture (`LostAndFoundServer`, `ClientHandler`, `NetworkClient`, `NetworkMessage`, `MessageType`)
- Broadcasts new reports and status changes in real time to all logged-in clients
- The server checks the login and the user's role. Only an admin can approve or reject claims, change an item's status and delete any item. Students can delete only their own lost reports
- Proof and contact notes of a claim are sent only to admins and to the person who made the claim
- Item details (description, location, reporter) are removed on the server before an item is sent to other students, so they cannot be used for a fake claim
- Secret question: the admin can add a question to a found item; the correct answer is never sent to students
- Item ID: the server gives every item its own random 6-digit ID. Only the admin and the student whose request is approved can see it. The student tells it at pickup, and the admin must enter it to return the item. If the admin cancels the approval, knowing the ID does not help anymore

### 4. Multithreading (`network/` & `service/`)
- **Server:**
  - `Server-Acceptor` thread accepting client sockets into a cached thread pool (`ExecutorService`)
  - Background task processor (`BlockingQueue<ServerTask>`) executing repository writes and running `MatchDetectorService` to broadcast potential `LOST` ↔ `FOUND` match notifications
  - `ScheduledExecutorService` running periodic background persistence and connection cleanup
- **Client:**
  - `Client-Socket-Listener` daemon thread listening for server broadcasts
  - Background notification worker (`BlockingQueue<String>` + `ExecutorService`) dispatching UI updates via `Platform.runLater(...)`
  - Async request sender (`ExecutorService`) keeping the JavaFX Application Thread responsive

### 5. Persistent Data Storage (`storage/`)
- `ItemRepository` & `FileItemRepository` using `ReentrantReadWriteLock` and atomic file writes to `data/campus_items.dat` (pre-seeded with initial campus items on first run). Items saved by an older version get their item ID when the server starts. If the file cannot be read, the server does not start, so the items are never replaced.
- `UserRepository` & `FileUserRepository` keep the accounts in `data/users.dat`. Passwords are stored as salted `PBKDF2WithHmacSHA256` hashes (`PasswordHasher`).

## Running in IntelliJ IDEA

The server is a separate program and must be running before anyone logs in.

1. Clone the repository, then open the folder you cloned it into with **File → Open...**. Set **Project SDK** to **JDK 21** or newer.
2. Load the dependencies: **Maven tool window → Reload All Maven Projects**.
3. Start the server: run `ServerMain.java`. The console shows `running on port 5555`.
4. Allow several client windows: **Run → Edit Configurations... → Launcher → Modify options → Allow multiple instances** (run `Launcher.java` once if it is not in the list).
5. Run `Launcher.java` once for each user and log in with a different demo account in each window.
6. To stop the server, type `exit` in its console. Closing a client window does not stop the server.

To connect from another computer, create a file named `client.properties` in the project folder there, with the address of the server computer:

```
host=192.168.1.20
port=5555
```

### Demo accounts

They are created in `data/users.dat` the first time the server starts. If `data/users.dat` was created by an older version, stop the server and delete that file to get these accounts.

| Student ID / user name | Password | Name | Role |
|---|---|---|---|
| 22010401 | 1234 | Ayşe Yılmaz | Student |
| 22010455 | 1234 | Mehmet Demir | Student |
| 22010512 | 1234 | Zeynep Kaya | Student |
| 22010623 | 1234 | Can Arslan | Student |
| 22010734 | 1234 | Selin Şahin | Student |
| admin | 1234 | Kampüs Güvenlik | Admin (use the **Admin Login** tab) |

## Contributing

Team workflow (in Turkish): [CONTRIBUTING.md](CONTRIBUTING.md)
