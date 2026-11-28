# Graph Report - d2c-food-android  (2026-11-28)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 122 nodes · 201 edges · 13 communities (7 shown, 6 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 3 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b7f1ef21`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- FirebaseRepositories.kt
- MainActivity.kt
- package.json
- DemoRepositories.kt
- UserProfile
- FirestoreModels.kt
- Role
- rules.test.js
- PricingCalculatorTest

## God Nodes (most connected - your core abstractions)
1. `UserProfile` - 15 edges
2. `AuthRepository` - 13 edges
3. `FirebaseAuthRepository` - 11 edges
4. `StoreRepository` - 10 edges
5. `MainActivity` - 10 edges
6. `Store` - 8 edges
7. `DemoAuthRepository` - 8 edges
8. `FirestoreStoreRepository` - 7 edges
9. `MenuItem` - 7 edges
10. `DemoStoreRepository` - 6 edges

## Surprising Connections (you probably didn't know these)
- `MainActivity` --calls--> `FirestoreStoreRepository`  [EXTRACTED]
  app/src/main/java/com/d2cfood/app/MainActivity.kt → app/src/main/java/com/d2cfood/app/data/firebase/FirebaseRepositories.kt
- `DemoStoreRepository` --implements--> `StoreRepository`  [EXTRACTED]
  app/src/main/java/com/d2cfood/app/data/demo/DemoRepositories.kt → app/src/main/java/com/d2cfood/app/data/Repositories.kt
- `D2CFoodApp()` --references--> `StoreRepository`  [EXTRACTED]
  app/src/main/java/com/d2cfood/app/MainActivity.kt → app/src/main/java/com/d2cfood/app/data/Repositories.kt
- `MainActivity` --references--> `StoreRepository`  [EXTRACTED]
  app/src/main/java/com/d2cfood/app/MainActivity.kt → app/src/main/java/com/d2cfood/app/data/Repositories.kt
- `DemoAuthRepository` --implements--> `AuthRepository`  [EXTRACTED]
  app/src/main/java/com/d2cfood/app/data/demo/DemoRepositories.kt → app/src/main/java/com/d2cfood/app/data/Repositories.kt

## Import Cycles
- None detected.

## Communities (13 total, 6 thin omitted)

### Community 0 - "FirebaseRepositories.kt"
Cohesion: 0.15
Nodes (6): FirestoreStoreRepository, toMenuItem(), toStore(), StoreRepository, MenuItem, Store

### Community 1 - "MainActivity.kt"
Cohesion: 0.14
Nodes (4): AuthRepository, D2CFoodApp(), LoginScreen(), MainActivity

### Community 2 - "package.json"
Cohesion: 0.18
Nodes (14): devDependencies, chai@^4.4.1, chai-as-promised@^7.1.1, firebase@^10.14.1, @firebase/rules-unit-testing@^3.0.4, mocha@^10.7.3, private, scripts (+6 more)

### Community 4 - "UserProfile"
Cohesion: 0.29
Nodes (3): FirebaseAuthRepository, toUserProfile(), UserProfile

### Community 5 - "FirestoreModels.kt"
Cohesion: 0.22
Nodes (6): MenuItemDto, StoreDto, StoreStatus, BUSY, CLOSED, OPEN

### Community 6 - "Role"
Cohesion: 0.22
Nodes (7): UserDto, MenuItemType, MULTI_OPTIONAL, SINGLE_REQUIRED, Role, CUSTOMER, STORE_OWNER

### Community 7 - "rules.test.js"
Cohesion: 0.25
Nodes (4): fs, { initializeTestEnvironment, assertSucceeds, assertFails }, path, RULES

## Knowledge Gaps
- **7 isolated node(s):** `BUSY`, `CLOSED`, `OPEN`, `MULTI_OPTIONAL`, `SINGLE_REQUIRED` (+2 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 38 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **6 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AuthRepository` connect `MainActivity.kt` to `FirebaseRepositories.kt`, `DemoRepositories.kt`, `UserProfile`?**
  _High betweenness centrality (0.077) - this node is a cross-community bridge._
- **What connects `BUSY`, `CLOSED`, `OPEN` to the rest of the system?**
  _7 weakly-connected nodes found - possible missing edges._
- **Should `MainActivity.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.14210526315789473 - nodes in this community are weakly interconnected._
- **Why does `UserProfile` connect `UserProfile` to `FirebaseRepositories.kt`, `DemoRepositories.kt`, `Role`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Why does `Role` connect `Role` to `MainActivity.kt`, `UserProfile`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._