# Changelog

Notable changes to the ObjectBox Java library.

For more insights into what changed in the database libraries, [check the ObjectBox C changelog](https://github.com/objectbox/objectbox-c/blob/main/CHANGELOG.md).

## 6.0.0-rc.2 - 2026-12-21

- Update Android and JVM libraries to database version `6.0.0-rc2-2026-12-20`.
  - Queries: "in" (one of) conditions on indexed integer properties (int, long, date, relation) now use the index instead of checking all objects.
  - Fixed concurrent write transactions failing a commit and then blocking all other writers.
  - Fixed indexes missing objects after a model update added a property along with its index: values that objects already had for that property were not indexed, so queries using the index (also vector search) did not find them. Objects have such values e.g. if they were synced from peers using a newer model, or if the property was removed and added again. Note: this applies to model updates from this version on; it does not repair existing indexes.
  - Fixed stale index entries when an indexed property value of an object changed from zero (or an empty string) to null: queries using the index still found the object by its old value, and the entry also stayed when the object was removed. Note: this does not repair existing index entries.
  - Fixed the order of query results by a float or double property having null values: nulls are first by default, but came after negative values and zero.
  - Windows: closing a store while a transaction or query was still active waited too long for it to finish (e.g. 16 s instead of 1 s for a transaction).
  - Vector search: improved caching of vectors, e.g. in concurrent situations.
- Queries: add `ignoreIndex()` for conditions that match most objects, e.g. a broad filter of a vector search: `Chunk_.fileKey.oneOf(keys).ignoreIndex()`. The condition is then checked per object instead of using the index of the property. Switch it on or off on a built query with `query.setParameterIgnoreIndex(Chunk_.fileKey, true)`.
- KSP: when using `@Convert`, correctly map Kotlin types (like `IntArray?` or `Array<Custom?>?`) to Java types.
- When using `@Convert`, support object type arrays, like `Array<ConvertedPoint>?` or `ConvertedPoint[]`. Previously, only primitive type arrays worked (like `IntArray` or `int[]`).

### Sync

- **Breaking:** Mesh Sync uses a new protocol version (3): nodes do not connect to nodes of previous versions.
* Mesh Sync: improved topology; nodes now choose their connections so that separated groups of nodes join.
* Mesh Sync: with sync filters, changes arriving via the server now also reach nodes that are only in the mesh.
* Mesh Sync: the sync flag `DebugLogMesh` logs connections at info level (so release builds include them too), e.g. discoveries, connects, disconnects and rejected peers with the reason.
* Sync client: tells the server again when all its outgoing changes were acknowledged, so the server can clean up the data it keeps for this client to detect changes sent twice. This did not work since version 5.0.

## 6.0.0-rc - 2026-11-16

### Highlights

- Faster vector search, typically 2-4x, while using 1/8 of the memory
- Late init of vector index parameters at runtime (e.g. the number of dimensions)
- Vector search with other conditions (filters) now returns the nearest matching objects
- Sync: efficient resync, e.g. after changing filter variables
- Sync: P2P Mesh Sync to exchange data without a server (Android)
- Kotlin: experimental KSP support (instead of kapt)

### General improvements and changes

- Requires Android apps to compile with SDK 36 (Android 16).
- Update Android and JVM libraries to database version `6.0.0-rc-2026-11-13`.
- **Experimental support for KSP**: when the plugin detects the [KSP plugin](https://kotlinlang.org/docs/ksp-quickstart.html) (`com.google.devtools.ksp`), it will configure the new experimental KSP processor [#1075](https://github.com/objectbox/objectbox-java/issues/1075)
  - Supports inline value classes like `UInt`.
  - Supports `@get:JvmName` to rename the getter of a property used in generated code.
- Admin: modernized user interface based on Vue.js 3 and Material Design 3
- Admin: optimized pages now loading faster
- Android: log messages now use the logcat tag "ObjectBox" (previously "Box")
- Closing a store with an open transaction created in the same thread now aborts the transaction with a warning instead of entering an infinite loop (still a programming error to avoid).
- Internal fixes and improvements
- The Android database libraries no longer prevent R8 from minifying an Android app build ("Missing classes detected while running R8.").
- objectbox-kotlin, objectbox-rxjava3 and objectbox-meshsync-android: require at least Kotlin compiler and standard library 2.2.0.
- ToOne: `setAndPutTarget()` and `setAndPutTargetAlways()` actually create the relation to the source object when the target object is new (its ID is 0).
- Query: `setParameters()` supports flex key/value conditions with integer and floating point values, e.g. of `equalKeyValue(key, long)` or `greaterKeyValue(key, double)`.
- Queries: remove deprecated `containsKeyValue()` condition, use the `equalKeyValue()` condition instead.
- Admin: remove deprecated `AndroidObjectBrowser` helper class, use `Admin` instead.
- Admin: make keep-alive service compatible with Android 14 and newer.
- ObjectBox Gradle plugin
  - Requires at least Gradle 8.3.
  - When using built-in Kotlin with Android Gradle Plugin 9, applies AGPs custom kapt plugin or suggests to add it, adds the ObjectBox Kotlin dependency.
  - Error when an index or a relation uses an existing UID, prevent creating duplicate UIDs for them
- ObjectBox Maven plugin: release `1.4.0-beta.1`, supports transforming entity classes with Java 11 byte code (class file major version 55).

### Vector search

- Vector quantization with TurboQuant enables much faster searches while preserving quality
  - New indexes with at least 32 dimensions hold their vectors in memory as TurboQuant4 (TQ4) by default: 1/8 of the memory of full-precision vectors, i.e. 8x the vectors fit in the same memory. Existing indexes keep running without quantization, unless they set one or are re-indexed.
  - The stored vectors remain full-precision: changing the quantization requires no data migration and no re-indexing.
  - Faster searches at the same recall (0.9-0.99): 1.5-2.4x on MNIST (784 dimensions), NYTimes (256) and DBpedia OpenAI embeddings (1536); about the same (0.9-1.25x) on lower dimensions like SIFT (128) and GloVe (100)
  - Faster index builds: 1.3-2.9x, growing with the dimensions
  - Searches rescore with full-precision vectors (from search level 4 on), so the results keep exact distances
  - To use another quantization, set `@HnswIndex(quantization = ...)`, see `VectorQuantization`: e.g. `SCALAR_QUANT_8` (1/4 of the full-precision memory; the most accurate estimates; for low to medium dimensions) or TurboQuant with 1, 1.5, 2 and 3 bits (to save memory at high dimensions).
- Faster vector search without quantization: 1.2-2.8x the search speed of version 5.4.2 (same parameters and recall); also faster index builds (e.g. 1.9x for GloVe).
- Simplified configuration: instead of tuning HNSW parameters like `neighborsPerNode` and `indexingSearchCount` yourself, choose one of 10 levels from fast to high quality (recall), handpicked from benchmarks on several public datasets.
  - Search levels trade search speed for quality: per query, e.g. `Doc_.embedding.nearestNeighbors(vector, 10).searchLevel(VectorSearchLevel.L6_QUALITY)` or `Query.setParameterSearchLevel()`, or set the default level of an index with `@HnswIndex(searchLevel = ...)` (default: `VectorSearchLevel.L4_BALANCED`). Previously, the advice was to search for more results than needed to improve quality; prefer a search level instead.
  - Build levels trade indexing time and memory for graph quality, for data that does not reach your recall target at the highest search levels: `@HnswIndex(buildLevel = ...)`, see `VectorBuildLevel`.
  - The individual parameters remain available for fine-tuning; new are oversampling and rescoring, per query (e.g. `nearestNeighbors(...).rescoreFactor(...)` or `Query.setParameterRescoreFactor()`) and per index (e.g. `@HnswIndex(quantizationRescoreFactor = ...)`).
  - `Property.nearestNeighbors()` now returns `NearestNeighborQueryCondition`, which offers these search parameters. Code compiled against a previous version needs to be recompiled. The old query API (`QueryBuilder`) offers them as e.g. `vectorSearchLevel()`.
- Late init for HNSW indexes with dimensions (and other parameters) known only at runtime, e.g. if the embedding model is chosen at runtime: flag the index with `@HnswFlags(lateInit = true)` (makes `@HnswIndex(dimensions)` optional) and set its parameters after opening the store with `BoxStore.initHnswIndex(property, HnswIndexParams)`; they are persisted and can be changed later (e.g. for another embedding model). To remove the objects instead of indexing them, pass an `HnswInitMode`. `BoxStore.getHnswIndexParams()` returns the parameters in effect.
- Reproducible graph builds, e.g. for tests: `HnswIndexParams.randomSeed()` seeds the random levels of new graph nodes (default: a random seed).
- Nearest neighbor search with other conditions now returns the nearest among the matching objects (previously: the nearest of all objects, of which only the matching ones remained, often fewer than requested). Few candidates are searched by brute force; otherwise, the graph search accepts only matching objects. Both limits are tunable per index (`@HnswIndex(bruteForceMaxCandidates = ..., filteredSearchMaxNodes = ...)`; default: 10,000 candidates and 25,000 explored nodes) and per query (e.g. `nearestNeighbors(...).bruteForceMaxCandidates(...)` or `Query.setParameterBruteForceMaxCandidates()`).
- Faster removal of objects from HNSW indexes at similar search quality: 7-45x the speed of version 5.4.2.
- The default `indexingSearchCount` (efConstruction) is now 128 instead of 100, e.g. on NYTimes: 1.55x the search speed at a recall of 0.9, and a maximum recall of 0.960 instead of 0.947. Existing indexes keep their value (unless specified) and are not re-indexed.
- **Breaking change**: removed `@HnswFlags(reparationLimitCandidates)`. Removing objects from an HNSW index is fast now, so the database no longer supports this flag.

### Sync

- **New** [Mesh Sync API](https://sync.objectbox.io/mesh-sync): peer-to-peer (P2P) synchronization between sync clients without a central server.
  - Attach a `MeshConfig` via `SyncBuilder.mesh()` and query the running mesh via `SyncClient.getMesh()` (state, connected peer count, statistics counters). Mesh configurations are created by ObjectBox platform libraries that provide a mesh network (transport).
  - New artifact `objectbox-meshsync-android`: provides the mesh network for Android using Google Nearby Connections. Add it next to the Sync variant of the Android library (like `objectbox-sync-android`) and create a mesh configuration with `AndroidMeshSync.createConfig(context, meshId)`. It includes the permissions required by Nearby Connections and the `play-services-nearby` dependency. See [its README for details](objectbox-meshsync-android/README.md).
  - New `MeshConfig` option `txLogMaxAgeSeconds()` (age-based pruning of the local TX logs; default: 8 hours).
- Requires a server that supports Sync protocol version 12.
- New resync: `SyncClient.requestResync()` reconciles a client with the server while keeping its local data and only transferring the differences (compares object IDs and content hashes; requires a server supporting Sync protocol version 12). Advanced tuning (typically not needed): `SyncBuilder.resyncAssumedChanges()` and `SyncClient.setResyncAssumedChanges()`.
- Changed sync filters (e.g. changed filter variables) now resync instead of resetting the client's data (with servers supporting Sync protocol version 12); `applyFilterVariables()` reconnects to apply changed variables.

## 6.0.0-beta3 - 2026-10-20

This pre-release was superseded by 6.0.0-rc, see there for details.

- Update Android and JVM libraries to database version `6.0.0-beta-2026-10-16`

## 6.0.0-beta2 - 2026-10-06

This pre-release was superseded by 6.0.0-rc, see there for details.

- Update Android and JVM libraries to database version `6.0.0-beta-2026-10-05`.

## 6.0.0-beta - 2026-07-14

This pre-release was superseded by 6.0.0-rc, see there for details.

- Update Android and JVM libraries to database version `6.0.0-beta-2026-07-13`

## 5.4.2 - 2026-05-05

- Update Android and JVM libraries to database version `5.3.2-2026-05-05`
  - Fixed a corner case with "unique replace on conflict" and absent (e.g. null) sync clock value
  - Internal fixes and improvements

## 5.4.1 - 2026-03-26

- Update Android and JVM libraries to database version `5.3.1-2026-03-26`

### Sync

- Critical fix for sync clock property handling

## 5.4.0 - 2026-03-24

- Update Android and JVM libraries to database version `5.3.0-2026-03-23`
- Admin: Status tab "Count and Sizes" and "System and Info" improved

### Sync

- Conflict resolution via the new annotations `@SyncClock` and `@SyncPrecedence` (allows last win with custom conflict
  resolution)
- Fix bad Sync client state after multiple full sync messages were interrupted
- Fix adding indexes to Sync types

## 5.3.0 - 2026-03-10

- Gradle plugin: to apply the plugin, it is no longer necessary to add a manual mapping of the plugin ID in your
  projects Gradle settings file. This was resolved by publishing Gradle plugin marker artifacts.
  [#960](https://github.com/objectbox/objectbox-java/issues/960)
- Gradle plugin: it is no longer necessary to apply the plugin after the dependencies block when manually including
  ObjectBox dependencies.
- Update database libraries for Android and JVM to database version `5.2.0-next-2026-03-10`
- (Minor) performance improvements of HNSW vector search on Linux ARM targets
                    
### Sync

- Sync protocol version 10
- SyncClient: support updating filter variables. After login, stage updates using put and remove, then schedule to send
  them to the server with `applyFilterVariables()`.
- Update client sync filters variables when online
- Clients report errors to the server

### Migration instructions

#### Drop the Gradle plugin ID mapping

If your `settings.gradle.kts` or `settings.gradle` file contains lines similar to:

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
    }
    
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "io.objectbox") {
                useModule("io.objectbox:objectbox-gradle-plugin:${requested.version}")
            }
        }
    }
}
```

Update them to remove the plugin mapping configuration:

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
    }
}
```

#### Apply the plugin using plugins syntax

If your build scripts are applying the plugin after the dependencies block similar to:

```kotlin
dependencies {
    // ...  
} 

apply(plugin = "io.objectbox")
```

Change them to apply the plugin using plugins syntax:

```kotlin
plugins {
    id("io.objectbox")
}

dependencies {
    // ...  
}
```

## 5.2.0 - 2026-02-16

- The [ObjectBox Gradle plugin](https://github.com/objectbox/objectbox-java-generator) requires JDK 11 and Android
  Gradle Plugin 8.1 or newer.
- Update database libraries for Android and JVM to database version `5.1.1-pre-2026-02-16`.
- Admin: new "Counts and Sizes" view (via Status page) to give an overview over all types their object counts and sizes
- Admin: fix reload via browser to stay on the page
- Admin: schema view to display flags as text
- Admin: refresh button for the data view

### Sync

- Add simplified `Sync.client(boxStore)` helper method. Move URL and credentials options to builder, add variants that 
  accept multiple URLs and credentials. Deprecate the existing helper methods.
- Add Sync client builder option to configure Sync behavior using 
  [SyncFlags](objectbox-java/src/main/java/io/objectbox/sync/SyncFlags.java).

## 5.1.0 - 2026-01-26

- Add [ObjectBoxThreadPoolExecutor](objectbox-java/src/main/java/io/objectbox/ObjectBoxThreadPoolExecutor.java), a
  default implementation of a `ThreadPoolExecutor` that properly cleans up thread-local Box resources.
- Add methods `newCachedThreadPoolExecutor()` and `newFixedThreadPoolExecutor()` to `BoxStore` to help create instances
  of `ObjectBoxThreadPoolExecutor` for common uses.
- Add methods `newCachedThreadPoolDispatcher()` and `newFixedThreadPoolDispatcher()` to the Kotlin extension functions
  for `BoxStore` to help create common coroutine dispatchers backed by an `ObjectBoxThreadPoolExecutor`.
- `BoxStore.runInTx` and `callInTx` close a write cursor even if the runnable or callable throws. This would previously
  result in cursor not closed warnings when the cursor was closed by the finalizer daemon. 
- `BoxStore` no longer gets stuck while closing when deleting transactions created in other threads with open relation
  cursors.
- Admin: the Schema view now shows if external name of types and properties if configured.
- Admin: the Schema view now shows the type as text (e.g. "String") instead of the internal type ID.
                          
### Sync

- New Sync protocol V8: using new clients also requires a server update
- Remove superfluous sync listener triggers when sync filters "report updates" (SKIP_TX)
- Sync clients compress earlier: reduces disk storage for outgoing data
- Reworked certificates for Apple platforms
- Removed support for older Sync protocol versions before 2024-09; protocol V5+ is now required.

## 5.0.1 - 2025-09-30

- Update runtime libraries for Android and JVM to database version `5.0.0-2025-09-27`.
- Fix a race condition with a closing store and still active transactions that kept the store from closing.
  For Android this may fix some rare ANR issues.

### Sync

- Add `filterVariables` option to `SyncClient` builder for [Sync filters](https://sync.objectbox.io/sync-server/sync-filters)
  introduced in version 5.0.

## 5.0.0 - 2025-09-17

- Includes runtime libraries for Android and JVM with database version `5.0.0-2025-09-16`.
  - Android: Prior to Android 8.0, don't crash when inserting objects with string lists whose size exceeds the local
    reference table size. [#1215](https://github.com/objectbox/objectbox-java/issues/1215) 
  - ToOne relations: when deleting an object with an ID larger than the maximum 32-bit unsigned integer 
    (`4_294_967_295`) that is used as the target object of a ToOne, correctly re-set the target ID of the ToOne to
    `0`. [objectbox-dart#740](https://github.com/objectbox/objectbox-dart/issues/740) 
- When re-creating a `BoxStore` for the same directory and `close()` wasn't called on the previous instance, don't throw
  an "Another BoxStore is still open for this directory" exception. Note that calling `close()` *is recommended* before 
  creating a new instance. [#1201](https://github.com/objectbox/objectbox-java/issues/1201)
- When using `BoxStoreBuilder.buildDefault()`, don't leak the Store when setting it as default fails.
- To help diagnose, print stacks of all threads in the internal thread pool if shutting it down takes too long when
  closing `BoxStore`.
- Remove deprecated APIs:
  - `Query.setParameters` methods that set a single parameter, use the `setParameter` methods instead.
  - `Box.removeByKeys`, use `Box.removeByIds` instead.
  - `BoxStore.sizeOnDisk`, use `getDbSize` or `getDbSizeOnDisk` instead which properly handle in-memory databases.
  - `BoxStoreBuilder.debugTransactions`, use `debugFlags(DebugFlags.LOG_TRANSACTIONS_READ | DebugFlags.LOG_TRANSACTIONS_WRITE)` instead.
  - `SyncServerBuilder` `peer` configuration options, use the `clusterPeer` options instead.
  - `io.objectbox.DebugFlags`, use `io.objectbox.config.DebugFlags` instead.
  - `ValidateOnOpenMode` constants, use `ValidateOnOpenModePages` instead.
  - DAOcompat compatibility query methods. Use the regular query API instead.           

### Sync

- Support Sync server version 5.0.
  - **User-Specific Data Sync**: support configuring [Sync filter](https://sync.objectbox.io/sync-server/sync-filters) 
    variables on `SyncClient`.

## 4.3.1 - 2025-08-12

- Requires at least Kotlin compiler and standard library 1.7.
- Data Observers: closing a Query now waits on a running publisher to finish its query, preventing a VM crash. [#1147](https://github.com/objectbox/objectbox-java/issues/1147)
- Update database libraries for Android and JVM to version `4.3.1` (include database version `4.3.1-2025-08-02`).

## 4.3.0 - 2025-05-13

- Basic support for boolean array properties (`boolean[]` in Java or `BooleanArray` in Kotlin).
- The Windows database library now statically links the MSVC runtime to avoid crashes in incompatible `msvcp140.dll` 
  shipped with some JDKs.
- External property types (via [MongoDB connector](https://sync.objectbox.io/mongodb-sync-connector)):
  - add `JSON_TO_NATIVE` to support sub (embedded/nested) documents/arrays in MongoDB
  - support ID mapping to UUIDs (v4 and v7)
- Admin: add class and dependency diagrams to the schema page (view and download).
- Admin: improved data view for large vectors by displaying only the first elements and the full vector in a dialog.
- Admin: detects images stored as bytes and shows them as such (PNG, GIF, JPEG, SVG, WEBP).

### Sync

- Add "Log Events" for important server events, which can be viewed on a new Admin page.
- Detect and ignore changes for objects that were put but were unchanged.
- The limit for message size was raised to 32 MB.
- Transactions above the message size limit now already fail on the client (to better enforce the limit).

## 4.2.0 - 2025-03-04

- Add new query conditions `equalKeyValue`, `greaterKeyValue`, `lessKeyValue`, `lessOrEqualKeyValue`, and 
  `greaterOrEqualKeyValue` that are helpful to write complex queries for [string maps](https://docs.objectbox.io/advanced/custom-types#flex-properties).
  These methods support `String`, `long` and `double` data types for the values in the string map.
- Deprecate the `containsKeyValue` condition, use the new `equalKeyValue` condition instead.
- Android: to build, at least Android Plugin 8.1.1 and Gradle 8.2.1 are required.

## 4.1.0 - 2025-01-30

- Vector Search: add new `VectorDistanceType.GEO` distance type to perform vector searches on geographical coordinates.
  This is particularly useful for location-based applications.
- Android: require Android 5.0 (API level 21) or higher.
- Note on Windows JVM: We've seen crashes on Windows when creating a BoxStore on some JVM versions.
  If this should happen to you, make sure to update your JVM to the latest patch release
  (8.0.432+6, 11.0.25+9, 17.0.13+11 and 21.0.5+11-LTS are known to work).

### Sync

- Add JWT authentication
- Sync clients can now send multiple credentials for login

## 4.0.3 - 2024-10-15

- Make closing the Store more robust. In addition to transactions, it also waits for ongoing queries. This is just an
  additional safety net. Your apps should still make sure to finish all Store operations, like queries, before closing it.
- [Flex properties](https://docs.objectbox.io/advanced/custom-types#flex-properties) support `null` map and list values.
- Some minor vector search performance improvements.

### Sync

- **Fix a serious regression, please update as soon as possible.**
- Add new options, notably for cluster configuration, when building `SyncServer`. Improve documentation.
  Deprecate the old peer options in favor of the new cluster options.
- Add `SyncHybrid`, a combination of a Sync client and a Sync server. It can be used in local cluster setups, in
  which a "hybrid" functions as a client & cluster peer (server).

## 4.0.2 - 2024-08-20

- Add convenience `oneOf` and `notOneOf` conditions that accept `Date` to avoid manual conversion using `getTime()`.
- When `BoxStore` is closing, briefly wait on active transactions to finish.
- Guard against crashes when `BoxStore` was closed, but database operations do still occur concurrently (transactions are still active).

## 4.0.1 - 2024-06-03

- Examples: added [Vector Search example](https://github.com/objectbox/objectbox-examples/tree/main/java-main-vector-search) that demonstrates how to perform on-device [approximate nearest neighbor (ANN) search](https://docs.objectbox.io/on-device-vector-search).
- Revert deprecation of `Box.query()`, it is still useful for queries without any condition.
- Add note on old query API methods of `QueryBuilder` that they are not recommended for new projects. Use [the new query APIs](https://docs.objectbox.io/queries) instead.
- Update and expand documentation on `ToOne` and `ToMany`.

## 4.0.0 - Vector Search - 2024-05-16

**ObjectBox now supports** [**Vector Search**](https://docs.objectbox.io/ann-vector-search) to enable efficient similarity searches.

This is particularly useful for AI/ML/RAG applications, e.g. image, audio, or text similarity. Other use cases include semantic search or recommendation engines.

Create a Vector (HNSW) index for a floating point vector property. For example, a `City` with a location vector:

```java
@Entity
public class City {

    @HnswIndex(dimensions = 2)
    float[] location;
    
}
```

Perform a nearest neighbor search using the new `nearestNeighbors(queryVector, maxResultCount)` query condition and the new "find with scores" query methods (the score is the distance to the query vector). For example, find the 2 closest cities:

```java
final float[] madrid = {40.416775F, -3.703790F};
final Query<City> query = box
        .query(City_.location.nearestNeighbors(madrid, 2))
        .build();
final City closest = query.findWithScores().get(0).get();
```

For an introduction to Vector Search, more details and other supported languages see the [Vector Search documentation](https://docs.objectbox.io/ann-vector-search).

- BoxStore: deprecated `BoxStore.sizeOnDisk()`. Instead use one of the new APIs to determine the size of a database:
  - `BoxStore.getDbSize()` which for a file-based database returns the file size and for an in-memory database returns the approximately used memory,
  - `BoxStore.getDbSizeOnDisk()` which only returns a non-zero size for a file-based database.
- Query: add properly named `setParameter(prop, value)` methods that only accept a single parameter value, deprecated the old `setParameters(prop, value)` variants.
- Sync: add `SyncCredentials.userAndPassword(user, password)`.
- Gradle plugin: the license of the [Gradle plugin](https://github.com/objectbox/objectbox-java-generator) has changed to the GNU Affero General Public License (AGPL).

## Previous versions

See the [Changelogs in the documentation](https://docs.objectbox.io/changelogs).
