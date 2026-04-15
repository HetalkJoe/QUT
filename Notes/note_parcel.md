# 源码
  * [项目地址](https://github.com/android/testing-samples)
  * 子模块：$ROOT\unit\BasicSample

## 业务源码
```java
/**
 * Model that stores a parcelable log of entries, each with a timestamp.
 */
public class LogHistory implements Parcelable {

    // Used to store the data to be used by the activity.
    private final List<Pair<String, Long>> mData = new ArrayList<>();

    // Creates an empty log.
    public LogHistory() { }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
        // Prepare an array of strings and an array of timestamps.
        String[] texts = new String[mData.size()];
        long[] timestamps = new long[mData.size()];

        // Store the data in the arrays.
        for (int i = 0; i < mData.size(); i++) {
            texts[i] = mData.get(i).first;
            timestamps[i] = mData.get(i).second;
        }
        // Write the size of the arrays first.
        out.writeInt(texts.length);

        // Write the two arrays in a specific order.
        out.writeStringArray(texts);
        out.writeLongArray(timestamps);
    }

    public static final Parcelable.Creator<LogHistory> CREATOR
            = new Parcelable.Creator<LogHistory>() {

        @Override
        public LogHistory createFromParcel(Parcel in) {
            return new LogHistory(in);
        }

        @Override
        public LogHistory[] newArray(int size) {
            return new LogHistory[size];
        }
    };

    /**
     * Returns a copy of the current data used by the activity.
     */
    public List<Pair<String, Long>> getData() {
        return new ArrayList<>(mData);
    }

    /**
     * Adds a new entry to the log.
     * @param text the text to be stored in the log
     * @param timestamp the current time in milliseconds since January 1, 1970 00:00:00.0 UTC.
     */
    public void addEntry(String text, long timestamp) {
        mData.add(new Pair<String, Long>(text, timestamp));
    }

    // Constructor used from the CREATOR field that unpacks a Parcel.
    private LogHistory(Parcel in) {
        // First, read the size of the arrays that contain the data.
        int length = in.readInt();

        // Create the arrays to store the data.
        String[] texts = new String[length];
        long[] timestamps = new long[length];

        // Read the arrays in a specific order.
        in.readStringArray(texts);
        in.readLongArray(timestamps);

        // The lengths of both arrays should match or the data is corrupted.
        if (texts.length != timestamps.length) {
            throw new IllegalStateException("Error reading from saved state.");
        }

        // Reset the data container and update the data.
        mData.clear();
        for (int i = 0; i < texts.length; i++) {
            Pair<String, Long> pair = new Pair<>(texts[i], timestamps[i]);
            mData.add(pair);
        }
    }
}
```
---

## 测试源码
```java
/**
 * Tests that the parcelable interface is implemented correctly.
 */
@RunWith(AndroidJUnit4.class)
@SmallTest
public class LogHistoryAndroidUnitTest {

    public static final String TEST_STRING = "This is a string";
    public static final long TEST_LONG = 12345678L;
    private LogHistory mLogHistory;

    @Before
    public void createLogHistory() {
        mLogHistory = new LogHistory();
    }

    @Test
    public void logHistory_ParcelableWriteRead() {
        // Set up the Parcelable object to send and receive.
        mLogHistory.addEntry(TEST_STRING, TEST_LONG);

        // Write the data
        Parcel parcel = Parcel.obtain();
        mLogHistory.writeToParcel(parcel, mLogHistory.describeContents());

        // After you're done with writing, you need to reset the parcel for reading.
        parcel.setDataPosition(0);

        // Read the data
        LogHistory createdFromParcel = LogHistory.CREATOR.createFromParcel(parcel);
        List<Pair<String, Long>> createdFromParcelData = createdFromParcel.getData();

        // Verify that the received data is correct.
        assertThat(createdFromParcelData.size()).isEqualTo(1);
        assertThat(createdFromParcelData.get(0).first).isEqualTo(TEST_STRING);
        assertThat(createdFromParcelData.get(0).second).isEqualTo(TEST_LONG);
    }
}
```
---

# 解释
## `logHistory_ParcelableWriteRead()` 测试方法详解

这个测试的目的是：**验证 LogHistory 的 Parcelable 序列化/反序列化是否正确工作**。

---

### 什么是 Parcel？为什么需要测试？

想象一个场景：你要把一个对象"打包"发送到另一个地方（比如 Activity 之间传递、设备旋转保存状态）。

```
原始对象 → 打包(Parcel) → 传输 → 拆包 → 新对象
```

**问题是：** 你怎么确定"拆包后的新对象"和"原始对象"数据一致？这就需要测试！

---

### 逐行解释（配合图解）

```java
@Test
public void logHistory_ParcelableWriteRead() {
```
👆 定义一个测试方法

---

#### 第1步：准备原始数据

```java
// Set up the Parcelable object to send and receive.
mLogHistory.addEntry(TEST_STRING, TEST_LONG);
```

**做了什么：** 创建一个 LogHistory 对象，添加一条测试数据

```
mLogHistory = {
    mData = [
        ("This is a string", 12345678L)
    ]
}
```

---

#### 第2步：创建一个空的 Parcel 容器

```java
// Write the data
Parcel parcel = Parcel.obtain();
```

**通俗理解：** 
- `Parcel.obtain()` 就像从池子里**拿一个空箱子**
- 这个箱子用来装你要"打包"的数据

```
parcel = [空箱子，准备装东西]
```

> 💡 **为什么用 obtain() 而不是 new？** 
> 这是 Android 的对象池模式，复用 Parcel 对象提高效率。

---

#### 第3步：把对象写入 Parcel

```java
mLogHistory.writeToParcel(parcel, mLogHistory.describeContents());
```

**通俗理解：** 把 LogHistory 的数据"打包"进箱子

```
parcel = [箱子，现在装着：
    length = 1
    texts = ["This is a string"]
    timestamps = [12345678]
]
```

**`describeContents()` 是什么？**
- 返回 0 表示普通数据
- 返回 CONTENTS_FILE_DESCRIPTOR 等表示包含文件描述符
- 这里是普通数据，所以是 0

---

#### 第4步：重置读取位置（关键！）

```java
// After you're done with writing, you need to reset the parcel for reading.
parcel.setDataPosition(0);
```

**这是最容易困惑的地方，用磁带比喻：**

```
写入过程：
[数据1] → [数据2] → [数据3] → [光标在这里📌]
                                  ↑
                            写完后光标在末尾

parcel.setDataPosition(0)：
[光标📌] → [数据1] → [数据2] → [数据3]
   ↑
把光标移回开头，准备从头读取
```

**如果不重置位置会怎样？**
- 从末尾开始读，读不到任何数据！
- 就像磁带放完了，不倒带就没法听

---

#### 第5步：从 Parcel 读取数据，创建新对象

```java
// Read the data
LogHistory createdFromParcel = LogHistory.CREATOR.createFromParcel(parcel);
```

**通俗理解：** 调用 LogHistory 的"拆包"方法，从箱子还原出一个新对象

```
createdFromParcel = LogHistory {
    mData = [
        ("This is a string", 12345678L)
    ]
}
```

**CREATOR 是什么？**
它是 Parcelable 接口要求的一个工厂对象，知道如何从 Parcel 创建对象：

```java
// LogHistory.java 中的定义
public static final Parcelable.Creator<LogHistory> CREATOR = new Parcelable.Creator<LogHistory>() {
    @Override
    public LogHistory createFromParcel(Parcel in) {
        return new LogHistory(in);  // 调用私有构造函数
    }
    // ...
};
```

---

#### 第6步：获取数据进行验证

```java
List<Pair<String, Long>> createdFromParcelData = createdFromParcel.getData();
```

获取新对象的内部数据列表

---

#### 第7步：验证数据是否一致

```java
// Verify that the received data is correct.
assertThat(createdFromParcelData.size()).isEqualTo(1);                    // ① 数量对不对？
assertThat(createdFromParcelData.get(0).first).isEqualTo(TEST_STRING);   // ② 文本对不对？
assertThat(createdFromParcelData.get(0).second).isEqualTo(TEST_LONG);    // ③ 时间戳对不对？
```

**翻译成人话：**
- ① "拆包后有1条数据吗？"
- ② "第一条数据的文本是 'This is a string' 吗？"
- ③ "第一条数据的时间戳是 12345678 吗？"

---

### 完整流程图

```
┌──────────────────────────────────────────────────────────────────┐
│                        测试流程                                   │
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│  1. 准备原始数据                                                  │
│     mLogHistory.addEntry("This is a string", 12345678L)          │
│                           ↓                                      │
│     ┌─────────────────────┐                                      │
│     │ LogHistory          │                                      │
│     │  └─ mData: [        │                                      │
│     │       ("This...",   │                                      │
│     │        12345678)    │                                      │
│     │     ]              │                                       │
│     └─────────────────────┘                                      │
│                           ↓                                      │
│  2. 获取空 Parcel                                                │
│     Parcel parcel = Parcel.obtain()                              │
│                           ↓                                      │
│     ┌─────────────────────┐                                      │
│     │ Parcel [空箱子]     │                                      │
│     └─────────────────────┘                                      │
│                           ↓                                      │
│  3. 写入数据                                                      │
│     mLogHistory.writeToParcel(parcel, 0)                         │
│                           ↓                                      │
│     ┌─────────────────────┐                                      │
│     │ Parcel [            │                                      │
│     │   length=1,         │                                      │
│     │   texts=[...],      │                                      │
│     │   timestamps=[...]  │                                      │
│     │ ] 📌←光标在末尾     │                                      │
│     └─────────────────────┘                                      │
│                           ↓                                      │
│  4. 重置光标位置                                                  │
│     parcel.setDataPosition(0)                                    │
│                           ↓                                      │
│     ┌─────────────────────┐                                      │
│     │ Parcel [            │                                      │
│     │ 📌length=1,         │← 光标回到开头                        │
│     │   texts=[...],      │                                      │
│     │   timestamps=[...]  │                                      │
│     │ ]                   │                                      │
│     └─────────────────────┘                                      │
│                           ↓                                      │
│  5. 从 Parcel 创建新对象                                          │
│     LogHistory.CREATOR.createFromParcel(parcel)                  │
│                           ↓                                      │
│     ┌─────────────────────┐                                      │
│     │ 新的 LogHistory     │                                      │
│     │  └─ mData: [        │                                      │
│     │       ("This...",   │                                      │
│     │        12345678)    │                                      │
│     │     ]              │                                       │
│     └─────────────────────┘                                      │
│                           ↓                                      │
│  6. 验证数据                                                      │
│     assertThat(size).isEqualTo(1)      ✓                         │
│     assertThat(text).isEqualTo("...")  ✓                         │
│     assertThat(time).isEqualTo(12345678) ✓                       │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

---

### 总结：为什么要这样测试？

| 验证点 | 目的 |
|--------|------|
| `writeToParcel` | 确保数据能正确写入 Parcel |
| `setDataPosition(0)` | 确保读取位置正确 |
| `CREATOR.createFromParcel` | 确保能从 Parcel 正确还原对象 |
| 三个 assertThat | 确保还原的数据与原始数据完全一致 |

这个测试确保了：**当你的 Activity 因为设备旋转需要保存/恢复 LogHistory 时，数据不会丢失或错乱！**