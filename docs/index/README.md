# 索引机制 RFC

## 背景

Halo 使用 Extension 存储业务数据，底层对应 ExtensionStore 记录。未使用索引时，列表查询需要从存储中读取该类型的全部记录，再在内存中过滤、排序和分页；数据量增长后，这会产生较大的数据库读取、反序列化和内存开销。

当前实现为每个 Extension 类型维护内存索引，将过滤、排序和分页尽量下推到索引层。索引保存索引键到 `metadata.name` 的映射，最终仍按名称从 ExtensionStore 加载完整记录。启动时可以通过索引快照恢复，快照不可用时再从数据库全量重建，详见 [Extension 索引启动快照](./snapshots.md)。

## 目标

- **提高查询效率**：通过索引直接定位符合条件的资源名称，避免扫描该类型的全部数据。
- **减少内存和读取开销**：仅按名称加载最终需要的 Extension，而不是将全部 Extension 加载到内存中处理。
- **优化排序和分页**：索引键本身按自然顺序存储，查询时可以按已注册的索引排序和分页。
- **减少启动重建开销**：在安全的生命周期节点保存索引快照，下次注册相同类型时优先恢复。

## 非目标

- 索引不是业务数据的唯一来源。数据库仍是唯一数据源，启动快照只是可以丢弃的缓存。
- 不感知绕过 `ReactiveExtensionClient` 创建、更新、删除路径的直接存储写入；这类写入不能保证运行期索引一致，并会使相关快照失效。
- 不在运行期或启动时执行全量索引一致性扫描；启动只校验快照元数据和指纹，写入时检查索引约束。

## 方案

### 索引模型

每个 Extension 类型对应一个 `Indices<E>`，其中包含若干按名称访问的索引。用户可以通过 `IndexSpecs` 声明两类值索引：

- **单值索引**：`IndexSpecs.single(name, keyType)`，每个资源产生一个键，适合唯一字段、时间、状态等。
- **多值索引**：`IndexSpecs.multi(name, keyType)`，每个资源产生一组键，适合标签、分类、贡献者等多值字段。

索引名是查询和排序时使用的逻辑名称，通常使用字段路径（如 `spec.name`、`spec.tags`），但不要求与对象属性名一致；真正取值由索引函数 `indexFunc` 决定。同一 Extension 类型内自定义索引名不能重复。键类型必须是可比较类型，`IndexSpecs` 的泛型约束为 `K extends Comparable<K>`，当前实际使用的类型包括 `String`、`Boolean`、`Integer`、`Long`、`Instant` 和枚举等。

系统会为每个 Extension 类型自动添加以下默认单值索引，注册自定义索引时无需重复声明：

|             索引名              |    键类型    | unique  | nullable |                       索引函数                       |
|------------------------------|-----------|---------|----------|--------------------------------------------------|
| `metadata.name`              | `String`  | `true`  | `false`  | `extension.getMetadata().getName()`              |
| `metadata.creationTimestamp` | `Instant` | `false` | `false`  | `extension.getMetadata().getCreationTimestamp()` |
| `metadata.deletionTimestamp` | `Instant` | `false` | `true`   | `extension.getMetadata().getDeletionTimestamp()` |

此外，每个类型还会自动添加名为 `metadata.labels` 的专用标签索引，用于 `LabelSelector`。它不属于 `ValueIndexSpec`，不应通过 `IndexSpecs` 重复声明，也不支持排序。

索引规范可以声明以下选项：

- `unique`：默认为 `false`；开启后，索引写入时检查键的唯一性。
- `nullable`：默认为 `true`；为 `false` 时，单值索引不允许索引函数返回 `null`。
- `version`：默认为 `1`。当 `indexFunc` 的语义发生变化（例如从原始值改为小写值）时必须递增版本，以触发快照失效和重建。

当前索引规范没有 `order` 字段。排序方向由查询时的 `Sort` 指定，排序字段必须是已注册的值索引名；对多值索引排序时使用该资源的最小键。索引就绪状态也不再由规范中的 `ready` 字段表达，而是由索引引擎在构建或恢复期间维护。

### 索引构建与维护

1. 调用 `SchemeManager.register(Class<E>, Consumer<IndexSpecs<E>>)` 注册 Extension 类型及其索引规范。
2. 系统合并默认索引、自定义索引和标签索引，形成一个类型对应的完整索引集合。
3. 类型注册后，索引初始化器暂停该存储前缀的新写入并等待在途写入结束，先尝试从快照恢复；恢复条件不满足时，从 ExtensionStore 分批读取记录并全量构建索引。
4. 初始化完成后索引标记为就绪；初始化期间到达的查询会等待就绪，不读取部分构建结果。
5. 后续通过 `ReactiveExtensionClient` 创建、更新或删除 Extension 时，由客户端维护对应索引。

索引快照保存在工作目录中，并与数据库检查点配合使用。只有检查点、资源身份、快照格式和完整索引定义指纹全部匹配时才恢复，否则重建该类型的全部索引。快照的保存时机、一致性保护和异常处理见 [Extension 索引启动快照](./snapshots.md)。

### 索引声明

当前代码中不存在 `@Index`、`@Indexes` 注解和 `IndexSpecRegistry`。所有索引都在注册 Extension 类型时通过 `SchemeManager.register` 声明。旧 `IndexSpec` 已废弃并仅保留兼容转换；新的读接口是 `ValueIndexSpec`，声明入口是 `IndexSpecs.single` 和 `IndexSpecs.multi`。

示例 Extension：

```java
@GVK(
    group = "my-plugin.guqing.io",
    version = "v1alpha1",
    kind = "Person",
    plural = "persons",
    singular = "person"
)
public class Person extends AbstractExtension {

    private PersonSpec spec;

    // getters and setters

    public static class PersonSpec {
        private String name;
        private Set<String> tags;

        // getters and setters
    }
}
```

通过 `IndexSpecs.single` 和 `IndexSpecs.multi` 声明索引，并在 `SchemeManager.register` 中注册：

```java
schemeManager.register(Person.class, indexSpecs -> {
    indexSpecs.add(IndexSpecs.<Person, String>single("spec.name", String.class)
        .indexFunc(person -> Optional.ofNullable(person.getSpec())
            .map(Person.PersonSpec::getName)
            .orElse(null)));

    indexSpecs.add(IndexSpecs.<Person, String>multi("spec.tags", String.class)
        .indexFunc(person -> Optional.ofNullable(person.getSpec())
            .map(Person.PersonSpec::getTags)
            .map(tags -> Set.copyOf(tags))
            .orElse(Set.of())));
});
```

`IndexSpecs.single` 和 `IndexSpecs.multi` 返回构建器，可以直接传给 `IndexSpecs.add`，也可以调用 `build()` 后传入。构建器提供 `indexFunc`、`unique`、`nullable` 和 `version` 方法；`indexFunc` 是必填项。单值索引的 `indexFunc` 返回单个键或 `null`，多值索引的 `indexFunc` 返回键集合，没有键值时返回空集合。

如果修改了索引函数但索引名称、类型和键类型不变，必须通过 `.version(n)` 递增版本，例如：

```java
schemeManager.register(Person.class, indexSpecs -> {
    indexSpecs.add(IndexSpecs.<Person, String>single("spec.name", String.class)
        .version(2)
        .indexFunc(person -> Optional.ofNullable(person.getSpec())
            .map(Person.PersonSpec::getName)
            .map(String::toLowerCase)
            .orElse(null)));
});
```

### 查询索引

旧的 `IndexedQueryEngine` 和 `ReactiveExtensionClient#indexedQueryEngine()` 已废弃。响应式代码通过 `ReactiveExtensionClient` 提供的以下方法查询索引：

|                        方法                         |            返回类型            |        说明         |
|---------------------------------------------------|----------------------------|-------------------|
| `listAll(Class<E>, ListOptions, Sort)`            | `Flux<E>`                  | 按索引过滤并排序后加载全部匹配资源 |
| `listAllNames(Class<E>, ListOptions, Sort)`       | `Flux<String>`             | 返回匹配资源名称，不加载完整资源  |
| `listTopNames(Class<E>, ListOptions, Sort, int)`  | `Flux<String>`             | 返回排序后的前 N 个资源名称   |
| `listBy(Class<E>, ListOptions, PageRequest)`      | `Mono<ListResult<E>>`      | 分页查询并加载完整资源       |
| `listNamesBy(Class<E>, ListOptions, PageRequest)` | `Mono<ListResult<String>>` | 分页查询资源名称          |
| `countBy(Class<E>, ListOptions)`                  | `Mono<Long>`               | 统计匹配资源数量          |

阻塞代码可以使用 `ExtensionClient` 中对应的同名方法。

`ListOptions` 由 `LabelSelector` 和 `FieldSelector` 组成。字段条件使用 `Queries` 构造，标签条件可以使用 `ListOptions.builder().labelSelector()` 或 `Queries.labelEqual`、`Queries.labelExists`、`Queries.labelIn`。示例：

```java
var options = ListOptions.builder()
    .andQuery(Queries.equal("spec.name", "alice"))
    .andQuery(Queries.isNull("metadata.deletionTimestamp"))
    .labelSelector()
    .eq("env", "prod")
    .end()
    .build();

Flux<String> names = client.listAllNames(
    Person.class,
    options,
    Sort.by(Sort.Order.asc("metadata.name")));

Flux<String> latestNames = client.listTopNames(
    Person.class,
    options,
    Sort.by(Sort.Order.desc("metadata.creationTimestamp"), Sort.Order.asc("metadata.name")),
    10);

Mono<ListResult<Person>> page = client.listBy(
    Person.class,
    options,
    PageRequestImpl.of(1, 20, Sort.by(Sort.Order.asc("metadata.name"))));

Mono<Long> total = client.countBy(Person.class, options);
```

查询条件中的字段名必须对应已注册的索引名；`metadata.name`、`metadata.creationTimestamp`、`metadata.deletionTimestamp` 可以直接使用，标签条件通过内置的 `metadata.labels` 索引处理。排序同样只支持已注册的值索引；多值索引使用最小键作为排序代表值。

`Queries` 提供 `equal`、`notEqual`、`in`、`lessThan`、`greaterThan`、`between`、`isNull`、`startsWith`、`endsWith`、`contains` 等字段条件，以及 `labelExists`、`labelEqual`、`labelIn` 标签条件，并通过 `and`、`or`、`not` 或 `Condition` 的对应方法组合。当前没有独立的 `isNotNull` 静态方法，可以使用 `Queries.isNull("metadata.deletionTimestamp").not()`。多值索引不支持范围比较和字符串匹配操作；字符串匹配还要求单值索引的键类型为 `String`。

对于通过路由参数接收查询条件的接口，可以继续使用 `IListRequest.QueryListRequest` 读取 `page`、`size`、`labelSelector` 和 `fieldSelector`，再通过 `SelectorUtil.labelAndFieldSelectorToListOptions` 转换；需要同时处理默认排序时，继承 `SortableRequest` 会更直接：

```java
var query = new SortableRequest(exchange);
var page = client.listBy(Person.class, query.toListOptions(), query.toPageRequest());
```

### 索引就绪与快照校验

- 注册 Extension 类型时，索引会先进入构建状态，再尝试从快照恢复或从数据库全量构建；完成后才标记为就绪。
- 查询在索引初始化期间等待就绪；初始化失败会移除部分索引并向调用方返回错误，后续注册可以重试。
- 快照恢复要求数据库检查点可用，且资源身份、快照格式、编解码版本和完整索引定义指纹全部匹配；任一条件不满足都会全量重建该类型。
- 运行期不执行全量索引一致性扫描；唯一性、非空等索引约束在写入索引时检查。
- 创建、更新、删除 Extension 时应通过 `ReactiveExtensionClient`（或对应的阻塞 `ExtensionClient`）执行，以同步维护索引。直接写入存储不会自动更新内存索引，并会使受影响类型的快照失效。

### Reconciler

对于 `syncAllOnStart` 为 `true` 的 Reconciler，`RequestSynchronizer` 启动时不再加载全部 Extension 对象，而是调用 `ExtensionClient.listTopNames` 获取资源名称，并按 `metadata.name` 升序每批读取 100 个名称。后续批次通过 `Queries.greaterThan("metadata.name", lastName)` 做键集分页，直到没有更多名称，然后将每个名称转换为 `Request` 加入队列。`ControllerBuilder.syncAllListOptions` 可以限制启动同步时参与查询的资源范围。

`GcSynchronizer` 同样通过索引获取待回收资源名称：它以 `metadata.deletionTimestamp` 非空（`Queries.isNull("metadata.deletionTimestamp").not()`）为条件，按每批 1000 个名称调用 `listTopNames`，并使用 `metadata.name` 键集分页，将结果转换为 `GcRequest` 入队，从而避免加载完整的 Extension 对象。

### 废弃 API 对照

|                       旧 API                        |                                             当前替代方式                                             |
|----------------------------------------------------|------------------------------------------------------------------------------------------------|
| `new IndexSpec()...`                               | `IndexSpecs.single` 或 `IndexSpecs.multi` 构建器                                                   |
| `IndexAttributeFactory`、`IndexAttribute`           | 构建器的 `indexFunc(...)`                                                                          |
| `@Index`、`@Indexes`、`IndexSpecRegistry`            | `SchemeManager.register(type, specs -> ...)`                                                   |
| `IndexSpec.order`、`IndexSpec.OrderType`            | 查询时传入 `Sort`                                                                                   |
| `IndexedQueryEngine`、`client.indexedQueryEngine()` | `ReactiveExtensionClient` 的 `listAllNames`、`listTopNames`、`listBy`、`listNamesBy`、`countBy` 等方法 |
| `QueryFactory`、`Query`                             | `Queries`、`Condition`                                                                          |
| `FieldSelector.builder()`                          | `ListOptions.builder()` 或 `FieldSelector.of(...)`                                              |

`IndexSpec`、`IndexAttribute`、`IndexAttributeFactory`、`IndexedQueryEngine`、`QueryFactory` 和 `Query` 目前仍以废弃 API 的形式保留以兼容旧代码，新代码不应再使用。
