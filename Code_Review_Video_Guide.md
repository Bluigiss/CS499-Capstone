# CS 499 Code Review Video: 20–30 Minute Show-and-Say Guide

This is a speaking guide for reviewing the existing Android Inventory App and its planned enhancement. Read it naturally, not like a formal speech. The full narration and demonstrations should take about **22–25 minutes** at a comfortable pace. If you need to shorten it, use the optional items marked “If time allows.”

The planned enhancement is low-stock inventory management: minimum-stock thresholds, low-stock and out-of-stock labels, search, filters, sorting, a low-stock summary, improved organization, tests, and a non-destructive SQLite migration.

**Accuracy note:** These are proposed changes, not features currently implemented. The exact course-outcome wording was not found in the project files. Replace each bracketed outcome prompt below with the number and exact wording from your official rubric before recording.

## Recording setup

Have the Android Studio project ready. If the app runs, have it open to the login or inventory screen. If you cannot run it, you can still record by walking through the source and XML layouts.

Open or bookmark these files:

- `LoginActivity.kt` and `MainActivity.kt` for account flow and navigation.
- `InventoryActivity.kt` and `InventoryAdapter.kt` for inventory display and actions.
- `AddEditItemActivity.kt` and `Item.kt` for input validation and the data model.
- `DBHelper.kt` for SQLite table creation, CRUD, and upgrades.
- `activity_inventory.xml`, `item_inventory_card.xml`, and `activity_add_edit_item.xml` for the interface.
- `ExampleUnitTest.java` to show the current test baseline.

You do not need to show every checklist item. Focus on the findings that you can point to in the code and connect to a practical enhancement.

## Timing map

| Section | Target time |
|---|---:|
| 1. Introduction and purpose | 1:30 |
| 2. App walkthrough and current functionality | 3:00 |
| 3. Software engineering and design | 5:00 |
| 4. Algorithms and data structures | 4:30 |
| 5. Databases | 5:00 |
| 6. Enhancement plan across the project | 2:30 |
| 7. Conclusion and instructor feedback | 1:00 |
| **Total** | **22:30** |

The times include brief pauses to navigate the app and point at code. Pause when a code example is important; do not rush just to finish the narration.

---

## 1. Introduction and purpose — 1 minute 30 seconds

**Show:** Start with the app if it runs. Otherwise show `activity_login.xml` or the project’s main source folder. Keep the screen simple while introducing the topic.

**Say:**

> “Hello. For this code review, I chose my Android Inventory App. It is a Kotlin application that lets a user create an account or log in, then manage inventory items. The application uses Android Activities for its screens, a RecyclerView for the inventory list, and a local SQLite database for its stored information.
>
> “I’ll review the code in the three required areas: software engineering and design, algorithms and data structures, and databases. For each area, I’ll first explain what the existing code does, then discuss limitations I noticed, and finally explain how I plan to enhance it.
>
> “My enhancement plan uses one central feature across all three areas: low-stock inventory management. Each item would have a minimum-stock threshold. The app could then identify items that need attention and let the user search, filter, and sort the inventory. I want to be clear that these low-stock features are planned work; they are not in the current version I’m reviewing.
>
> “I’ll focus on practical code-review questions such as whether responsibilities are clear, whether input and database operations are handled safely, whether the data structures are appropriate, and whether an update could preserve existing data.”

**Pause:** Give the viewer a few seconds to see the app or project. Then move to the walkthrough.

## 2. App walkthrough and current functionality — 3 minutes

### 2.1 Login and navigation — about 1 minute

**Show:** `LoginActivity.kt`; point to `attemptLogin()` and `createAccount()`. Then show `MainActivity.kt`.

**Say:**

> “I’ll start with the current user flow. In `LoginActivity`, the user can enter a username and password. The code checks that the fields are not empty and then asks the database helper whether the credentials match a stored account. If the login succeeds, it gets the user ID and passes that ID to the next screen.
>
> “The same screen has an account-creation flow. It checks for empty input, checks whether the username already exists, and then asks the database helper to create the account. These checks cover some basic input conditions, although later I’ll discuss credential storage as a limitation.
>
> “`MainActivity` is the navigation screen. It can open the inventory, open the add-item screen, or open the permission screen. It passes the user ID to the inventory-related screens. Passing that ID is important because inventory records are intended to belong to a particular user.”

**Show:** `MainActivity.kt`, tracing the inventory and add-item button click listeners. Do not spend time on every Android setup line.

### 2.2 Inventory and item entry — about 2 minutes

**Show:** If available, demonstrate the app: navigate to inventory, add a sample item, increase and decrease quantity, then return to the list. If the app cannot run, show `InventoryActivity.kt` and `activity_inventory.xml`.

**Say:**

> “On the inventory screen, `InventoryActivity` creates the database helper, reads the user ID passed from the previous screen, and loads that user’s items. The layout has a RecyclerView and an add-item button. The current list displays the item name and quantity.
>
> “The adapter is responsible for connecting an item to its card on the screen. It fills in the name and quantity and sets up the increase, decrease, and delete buttons. The Activity provides the actions for those buttons. Increasing a quantity updates the item in the database; decreasing only happens when the quantity is greater than zero; deleting removes the item from the database and the displayed list.
>
> “The add-item screen accepts a name and quantity. It trims the name, checks that the required values were entered, converts the quantity to an integer, and rejects a negative or invalid quantity. The save operation then inserts a new item, or uses its edit path if an item ID was provided.
>
> “This is the basic behavior I want to preserve. My enhancement should extend this inventory workflow rather than turn the project into a different kind of application.”

**Optional, if time allows:** Show the empty/error input behavior in the running app. Explain that this demonstrates existing validation, but do not claim the app already validates a minimum threshold.

## 3. Category One: Software Engineering and Design — 5 minutes

### 3.1 What the design currently does — about 1 minute

**Show:** `InventoryActivity.kt`, `InventoryAdapter.kt`, and `AddEditItemActivity.kt`. Briefly point out their different responsibilities.

**Say:**

> “For software engineering and design, the current app has several useful pieces: Activities handle screens and user interaction, an adapter binds the list, an `Item` data class represents inventory records, and `DBHelper` handles database operations. The XML layouts are separate from the Kotlin code that controls them.
>
> “That gives the project a starting level of organization. For example, the adapter does not create the database tables, and the database helper does not draw the RecyclerView cards. The design is understandable for a small prototype. The main concern is that the boundaries are not complete: the Activities still coordinate UI actions and call database methods directly.”

### 3.2 Review findings — about 2 minutes

**Show:** In `InventoryActivity.kt`, point to the `DBHelper` property and one or two callbacks where it is called. Then show `InventoryAdapter.kt` and its `notifyDataSetChanged()` use from the Activity context.

**Say:**

> “The first design finding is that the Activity is doing more than presenting the screen. It loads data, performs writes, updates the list, and coordinates each user action. For a small app this works, but adding search, filters, summaries, and stock rules directly here could make this class harder to understand and harder to test.
>
> “I plan to introduce an inventory repository between the Activity and `DBHelper`. The Activity would ask the repository to load or change items. The repository would centralize inventory operations, and reusable rules such as validation and stock-status classification could live in testable code. The database helper would remain responsible for SQLite details. That separation gives each part a more focused job.”

**Show:** Point to `notifyDataSetChanged()` in `InventoryActivity.kt`, and then the button setup in `InventoryAdapter.kt`.

**Say:**

> “A second finding is that the whole list is refreshed after a quantity change. That is easy to understand and may be fine for a small number of records, so I would not call it a serious performance problem in this app. As the list grows or becomes more interactive, I could update only the affected item using a more targeted RecyclerView update mechanism. I would make that change because it improves clarity and avoids unnecessary rebinding, not just to add complexity.”

**Show:** In `AddEditItemActivity.kt`, point out that it can load an item by ID, then show `InventoryAdapter.kt` where the visible actions are increase, decrease, and delete.

**Say:**

> “I also noticed that the form has an edit path when it receives an item ID, but the current inventory adapter does not show an edit action. That means the editing capability is not clearly reachable from the inventory screen. My enhancement plan should either add an edit control and test that flow or keep the feature out of scope. Since the plan includes minimum-stock thresholds on existing items, I would add a clear edit path so users can adjust an item’s name, quantity, and threshold.”

### 3.3 Reliability, security, and testing — about 1 minute

**Show:** In `AddEditItemActivity.kt`, point to the insert/update call and the success Toast. Then show `ExampleUnitTest.java`.

**Say:**

> “There is also a reliability issue in the save flow. The screen displays an ‘Item added’ or ‘Item updated’ message, but it does not check whether the database operation succeeded before showing that message. The quantity and delete actions also do not report a failed write. I plan to check operation results and show appropriate feedback, so the interface does not claim success when a write did not happen.
>
> “The current local unit test is a placeholder arithmetic test. It does not test inventory behavior. I would replace or supplement it with tests for validation, stock classification, and filtering and sorting.
>
> “One security limitation is that the app stores passwords directly in SQLite. Parameterized queries help keep user input from being interpreted as SQL, but they do not encrypt or safely hash a stored password. This is a prototype limitation. Before presenting the app as suitable for real accounts, I would use an appropriate, well-reviewed credential-storage or authentication approach instead of inventing my own.”

### 3.4 Planned design improvement and outcomes — about 1 minute

**Show:** A simple diagram or say the flow while pointing to the project files:

`Activity/UI → InventoryRepository → DBHelper / SQLite`

**Say:**

> “My software-design enhancement is therefore not only adding a screen control. I plan to separate the UI, inventory operations, and database access; add reusable validation and status rules; make the edit flow accessible; and report operation failures clearly. The new form field and inventory labels should also use the project’s existing screen patterns so the feature feels consistent.
>
> “The skills I expect to demonstrate are requirements analysis, modular design, maintainability, input validation, user-centered design, and testing. This connects to [outcome number and exact wording from your course rubric]. The evidence will be the separation of responsibilities and tests showing that the new behavior works.”

**Transition:** “Next, I’ll explain the list and the algorithm I plan to use to find and prioritize items.”

## 4. Category Two: Algorithms and Data Structures — 4 minutes 30 seconds

### 4.1 Existing data structure and operations — about 1 minute

**Show:** `Item.kt`, then the `items` mutable list in `InventoryActivity.kt`. Show `getAllItemsForUser()` in `DBHelper.kt` if you can navigate quickly.

**Say:**

> “The current data model is a Kotlin data class called `Item`. It contains an ID, a name, and a quantity. `InventoryActivity` stores the loaded items in a mutable list, and the RecyclerView adapter displays that list. When the Activity loads inventory, `DBHelper` asks SQLite for records matching the current user ID and orders them by name.
>
> “The current operations are straightforward: add an item, increase or decrease its quantity, and delete it. The decrease action checks that the quantity is above zero, so it avoids reducing the value below zero through that button. There is not currently a search algorithm, status filter, or urgency sort in the app. I’m identifying those as possible enhancements, not existing features.”

### 4.2 Define the planned stock rules — about 1 minute

**Show:** Write or display three example rows:

```text
Printer paper: quantity 20, minimum 10 → In stock
Ink cartridges: quantity 3, minimum 5 → Low stock
Shipping boxes: quantity 0, minimum 10 → Out of stock
```

**Say:**

> “The planned data model adds a minimum quantity to each item. The rule needs to be clear and consistent. I would classify an item with quantity zero as out of stock. If the quantity is greater than zero but less than or equal to the minimum, it is low stock. If the quantity is greater than the minimum, it is in stock.
>
> “For example, if the minimum for ink cartridges is five and there are three left, that item is low stock. If the quantity is zero, it is out of stock and should be displayed as the most urgent status. If the minimum is zero, then any positive quantity is in stock under this rule. I would validate that both quantity and minimum quantity cannot be negative.”

### 4.3 Explain search, filter, and sort — about 1½ minutes

**Show:** Point to the proposed inventory screen design in the enhancement plan or sketch the controls: search field, All/Low Stock/Out of Stock filters, sort options, and summary.

**Say:**

> “The user should be able to search by item name, select a status filter, and choose a sort order. I would first examine each item in the list. If its name does not match the search text, I skip it. Then I determine its stock status. If it does not match the selected filter, I skip it. The remaining items form the visible result list.
>
> “For sorting, I would support alphabetical name order, quantity from lowest to highest, and urgency. For urgency, out-of-stock items come first, then low-stock items, and then adequately stocked items. Within a status group, I can compare shortage—the minimum quantity minus the current quantity—and put the largest shortage first. Item name can be a final tie-breaker, so the order stays predictable.
>
> “The screen can also show a summary, such as the number of items and how many are low stock. That summary should be based on the complete inventory, not accidentally on only the currently visible search results, unless I explicitly design it to summarize the filtered results. I would decide and label that behavior clearly.”

### 4.4 Data structure choice, complexity, and tests — about 1 minute

**Show:** Return to `Item.kt` or the list in `InventoryActivity.kt`.

**Say:**

> “I plan to keep a list of items rather than introducing a more complicated data structure. For the expected size of a personal inventory, a list is simple and sufficient. The search and filter pass checks each item once, so it is O of n. Sorting the matching items is approximately O of n log n, so sorting is the dominant step. This is appropriate for the app’s expected scale. If the inventory later became very large, I would measure performance before deciding whether to move more filtering into the database or use another approach.
>
> “I would test an empty inventory, an empty search, case-insensitive matching if that is the intended behavior, quantities of zero and exactly equal to the minimum, values above the minimum, negative input rejection, duplicate names, and equal-priority sorting. These tests would check both edge cases and predictable output.”

**Say:**

> “The skills shown here are choosing a suitable data structure, decomposing a problem into filtering and sorting, analyzing efficiency, and testing boundary conditions. This connects to [outcome number and exact wording from your course rubric] because the feature applies an algorithm to a real application problem and gives me a measurable way to explain its efficiency.”

**Transition:** “The next category is how that new minimum quantity would be stored safely.”

## 5. Category Three: Databases — 5 minutes

### 5.1 Existing tables and CRUD — about 1 minute

**Show:** `DBHelper.kt`, pointing to the table names and `onCreate()`.

**Say:**

> “The database layer is in `DBHelper`, which extends Android’s `SQLiteOpenHelper`. The current users table has an ID, username, and password. The items table has an ID, item name, quantity, and user ID. That user ID connects an inventory item to the account that owns it.
>
> “The helper creates both tables and includes account lookups as well as item insert, update, delete, and read operations. For example, `getAllItemsForUser` filters items by user ID and sorts by item name. In the login lookup, the query uses placeholders and passes the username and password separately. That is preferable to building a SQL statement by concatenating user input.”

### 5.2 Analyze migration and data ownership — about 1½ minutes

**Show:** `DATABASE_VERSION` and `onUpgrade()`. Read or trace the DROP statements.

**Say:**

> “The most significant database finding is the current upgrade behavior. The version is one, and `onUpgrade` drops the users and items tables before recreating them. That may appear to work during early development, but if a user has data and an app update triggers this method, the user’s account and inventory would be deleted. A schema upgrade should preserve data whenever possible.
>
> “A second finding is that retrieval is scoped to the current user, but the current update and delete methods use only the item ID. I plan to pass the user ID to those methods and use both the item ID and user ID in the condition. That makes the ownership rule consistent across reading and changing records and reduces the chance of an incorrect ID affecting another user’s item.
>
> “The table definitions could also be stronger about data integrity. The app checks some values in the form, but constraints such as required names and nonnegative quantities can help protect the stored data if a write comes from another path. A foreign key could express the relationship between an item and a user, provided foreign-key enforcement is enabled and existing data is handled appropriately.”

### 5.3 Explain the planned schema migration — about 1½ minutes

**Show:** Display this proposed schema addition in a note or point to the enhancement plan. Make clear it is not in the current source:

```sql
minimum_quantity INTEGER NOT NULL DEFAULT 0
```

**Say:**

> “To support low-stock management, each item needs a minimum quantity. I plan to add a `minimum_quantity` integer column with a default of zero. The default allows existing rows to remain valid when the new column is added.
>
> “I would increase the database version to two and write a version-one-to-version-two migration using `ALTER TABLE` to add the column. The migration should not drop either table. Existing inventory records remain in place and receive a minimum quantity of zero until the user chooses a different threshold.
>
> “I would test two scenarios. First, a fresh install should create the new schema correctly. Second, I would create a version-one database containing a user and several items, run the migration, and verify that the account and all item values remain while the new column has the expected default. Testing only a fresh install would not prove that the migration preserves existing data.”

### 5.4 Queries, outcomes, and security — about 1 minute

**Show:** `getAllItemsForUser`, `insertItem`, `updateItem`, and `deleteItem` as appropriate. Do not try to read every line.

**Say:**

> “The low-stock list could be determined in application code after loading the user’s items, or with a database query such as selecting rows where the quantity is less than or equal to the minimum quantity. Either way, the query or operation should remain scoped to the signed-in user and use bound values for user input. For this app’s expected size, loading the user’s list and filtering it may be simpler; I would avoid adding indexes unless performance or scale justified them.
>
> “The password field is another important limitation. It is stored as supplied in the database. Bound query parameters help with SQL injection, but they do not make a plaintext password safe. Before using this for real authentication, I would use a vetted credential solution suitable to the project rather than calling this local prototype secure.
>
> “The database skills I would demonstrate are relational design, CRUD operations, parameterized queries, ownership rules, data integrity, versioning, and migration testing. This connects to [outcome number and exact wording from your course rubric] because I’m modifying a data model while preserving existing records and verifying that behavior.”

## 6. Enhancement plan across the project — 2 minutes 30 seconds

**Show:** Return to the enhancement plan or put a short ordered list on screen.

**Say:**

> “The plan is to make the changes in an order that keeps the feature coherent and reduces risk.
>
> “First, I’ll add the minimum quantity to the `Item` model and decide on the exact stock-status rules. I’ll add unit tests for those rules, including the zero-quantity and equal-to-threshold cases.
>
> “Second, I’ll update the add and edit form so a user can set the minimum quantity, and I’ll validate that the value is present and nonnegative. I’ll provide an edit action from the inventory screen so an existing item can be changed.
>
> “Third, I’ll update the SQLite schema with a versioned, non-destructive migration. I’ll test both a clean database and an upgrade containing existing records before relying on the new column.
>
> “Fourth, I’ll organize inventory operations behind a repository and make the update and delete operations user-scoped. I’ll check database results and show accurate feedback instead of reporting success unconditionally.
>
> “Finally, I’ll add search, status filters, sorting, and a low-stock summary to the inventory screen, then test the user-visible behavior and the algorithmic edge cases.
>
> “I’m keeping the scope focused. I’m not starting with cloud synchronization, barcode scanning, push notifications, complex analytics, or a full architecture rewrite. SMS is optional in the plan and would come only after the core feature works. This makes the enhancement achievable while still giving me meaningful evidence in all three categories.”

**Show:** If time allows, point to the current `PermissionActivity` or manifest only long enough to make this point.

**Say:**

> “The project has an SMS permission flow, but sending an SMS is not the core inventory feature. I would keep SMS optional so the app does not depend on a physical phone or extra permission just to demonstrate low-stock management.”

## 7. Conclusion and instructor feedback — 1 minute

**Show:** Return to the running app, inventory layout, or a simple summary slide.

**Say:**

> “To summarize my review, the current app already provides account creation and login, basic inventory operations, a RecyclerView list, and local SQLite persistence. I found several areas to improve: the Activity directly coordinates database work, the edit flow is not exposed in the list, write results are not always checked, and the database upgrade currently drops existing tables.
>
> “My planned low-stock enhancement gives me a practical way to address those findings. It adds reusable stock rules and a searchable, sortable list; it extends the item model; and it requires a migration that preserves existing records. The algorithm and database work can both be tested.
>
> “The outcomes I connected to this work are [briefly name the outcome numbers]. I would appreciate feedback on whether the scope and order of these enhancements are appropriate for the final ePortfolio artifact, especially the balance between the core low-stock feature and the supporting design and database improvements. Thank you.”

## Final recording checklist

- [ ] The video is between 20 and 30 minutes; the suggested pace is about 22–25 minutes.
- [ ] I show the current app or source while describing existing functionality.
- [ ] I clearly distinguish current behavior from planned low-stock features.
- [ ] I discuss concrete findings in software design, algorithms and data structures, and databases.
- [ ] I explain the list choice, filtering/sorting approach, and approximate complexity.
- [ ] I explain why dropping tables during an upgrade risks data loss and how a migration preserves records.
- [ ] I replace every course-outcome placeholder with the exact official wording.
- [ ] I speak naturally, pause to show relevant code, and invite instructor feedback.
