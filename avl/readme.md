## [avl](https://github.com/conetex/structure/tree/main/avl)

provides AVL tree based Java collections for key-value lookup (Map),
unique elements (Set), and double-ended queues (Deque).

AVL tree (named after inventors Adelson-Velsky and Landis) is a self-balancing binary search tree.

### Installation

Build with Maven and JDK 18 or newer. 
Add the dependency to your application's `pom.xml`:

```xml
<dependency>
    <groupId>com.conetex.structure</groupId>
    <artifactId>avl</artifactId>
    <version>0.0.1</version>
</dependency>
```

### Usage

the Java package is `com.conetex.structure.avl`.

`AvlMap`, `AvlSet`, and `AvlDeque` implement the JDK interfaces `Map`, `Set`,
and `Deque`, respectively. Use the usual interface methods for common operations:

```java
import com.conetex.structure.avl.AvlDeque;
import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;

import java.util.Deque;
import java.util.Map;
import java.util.Set;

Map<String, String> names = new AvlMap<>();
names.put("AV", "Georgy Maximovich Adelson-Velsky");
names.put("L", "Evgenii Mikhailovich Landis");
String name = names.get("AV"); // "Georgy Maximovich Adelson-Velsky"

Set<Integer> ids = new AvlSet<>();
ids.add(7);
boolean present = ids.contains(7); // true

Deque<String> tasks = new AvlDeque<>();
tasks.offer("1. test");
tasks.offer("2. package");
tasks.offer("3. install");
String next = tasks.poll(); // "1. test"
       next = tasks.poll(); // "2. package"
       next = tasks.poll(); // "3. install"
```

**Differences to check before switching implementations:**

- **Map:** `keySet()`, `values()`, and `entrySet()` return unmodifiable snapshots
  ordered by key, not live views. `clear()` is unsupported, and `replaceAll()`
  fails on a nonempty map because its entries are immutable. Do not assume that
  inherited `Map` default methods such as `computeIfAbsent()` or `merge()` are atomic.
- **Set:** Iteration follows natural order. Single-element removal works;
  `clear()`, `removeAll()`, and `retainAll()` are unsupported. `removeIf()` fails
  when an element matches because iterator removal is unsupported. Concurrent
  `add()` calls for the same element can both return `true`. The current
  `toArray()` overloads recurse; copy elements by iterating explicitly.

#### Examples

[ApiTest.java](src/test/java/com/conetex/structure/avl/test/ApiTest.java)
contains executable examples for `Map`, `Set`, and `Deque`, from everyday
operations to bulk operations, traversal, and AVL-specific methods. It also
shows unsupported operations. The `AvlSet` array examples are disabled until
the recursion is fixed.

Run the examples or the full AVL test suite from the repository root:

```sh
mvn -pl avl -am -Dtest=ApiTest test
mvn -pl avl -am test
```

## Documentation
See
- [Architecture](doc/architecture/architecture.md)
- [Architecture decision records](doc/ADRs/architecture-decision-records.md)
- [Known issues](doc/KIs/known-issues.md)

## Contributing
see the general [contribution guide](../CONTRIBUTING.md) before changing
implementation or documentation.

## Build
From the repository root, install the AVL
module and its parent POM into your local Maven repository:

```sh
mvn -pl avl -am install
```

