# NeoForge 1.21.1 Mod Template

A ready-to-use addon template for **Minecraft 1.21.1** using **NeoForge 21.1.172**.

## Project Structure

```
src/main/java/com/example/examplemod/
├── ExampleMod.java              # Mod entrypoint (@Mod)
├── ExampleModConfig.java        # Common config (TOML)
├── block/
│   └── ExampleBlock.java        # Custom block with right-click interaction
├── item/
│   └── ExampleSwordItem.java    # Custom sword with on-hit hooks
├── registry/
│   ├── ModBlocks.java           # DeferredRegister for blocks
│   ├── ModItems.java            # DeferredRegister for items
│   └── ModCreativeTabs.java     # Creative tab registration
├── event/
│   └── ModEvents.java           # Game event subscribers
└── datagen/
    ├── ModDatagen.java           # GatherDataEvent entry point
    ├── ModBlockStateProvider.java
    ├── ModItemModelProvider.java
    ├── ModLanguageProvider.java
    ├── ModLootTableProvider.java
    ├── ModRecipeProvider.java
    ├── ModBlockTagsProvider.java
    └── ModItemTagsProvider.java
```

## Quick Start

### 1. Prerequisites
- **JDK 21** (required by NeoForge 1.21.1)
- **IntelliJ IDEA** or **Eclipse**

### 2. Rename the mod

Edit **`gradle.properties`** — change these five values:

| Key | Example |
|---|---|
| `mod_id` | `myawesomemod` |
| `mod_name` | `My Awesome Mod` |
| `mod_group_id` | `com.yourname.myawesomemod` |
| `mod_authors` | `YourName` |
| `mod_version` | `1.0.0` |

Then do a project-wide **Find & Replace**:
- `examplemod` → your `mod_id`
- `com.example.examplemod` → your `mod_group_id`
- `ExampleMod` → your main class name

### 3. Generate the IDE project

```bash
# IntelliJ
./gradlew genIntellijRuns

# Eclipse
./gradlew genEclipseRuns
```

### 4. Run the client

```bash
./gradlew runClient
```

### 5. Generate data (models, recipes, tags, etc.)

```bash
./gradlew runData
```

Generated files appear in `src/generated/resources/` and are automatically included in builds.

### 6. Build the JAR

```bash
./gradlew build
# Output: build/libs/<mod_id>-<version>.jar
```

---

## Adding Content

### New Block

```java
// In ModBlocks.java
public static final DeferredBlock<Block> MY_BLOCK = BLOCKS.registerSimpleBlock(
    "my_block",
    BlockBehaviour.Properties.of().strength(2.0f)
);

// In ModItems.java
public static final DeferredItem<BlockItem> MY_BLOCK_ITEM =
    ITEMS.registerSimpleBlockItem("my_block", ModBlocks.MY_BLOCK);
```

Then add it to your creative tab, blockstate/model datagen, loot table, and tags.

### New Item

```java
// In ModItems.java
public static final DeferredItem<Item> MY_ITEM = ITEMS.registerSimpleItem(
    "my_item",
    new Item.Properties().stacksTo(16)
);
```

### New Event Handler

```java
@EventBusSubscriber(modid = ExampleMod.MOD_ID)
public class MyEvents {
    @SubscribeEvent
    public static void onSomeEvent(SomeEvent event) { ... }
}
```

Use `bus = EventBusSubscriber.Bus.MOD` for mod lifecycle events (register, setup, etc.).

---

## NeoForge 1.21.1 Version Pins

| Component | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.172 |
| ModDev Gradle plugin | 2.0.78 |
| Parchment mappings | 2024.11.17 |
| Java | 21 |
| `pack_format` | 34 |

---

## License

MIT — do whatever you like with this template.
