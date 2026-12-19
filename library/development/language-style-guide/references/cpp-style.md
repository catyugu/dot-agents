# C++ 风格指南 — 落地细则

Source: <https://google.github.io/styleguide/cppguide.html>、<https://isocpp.github.io/CppCoreGuidelines/CppCoreGuidelines>（C++ Core Guidelines）
配套：clang-format + clang-tidy（或 cpplint）+ sanitizer；先以仓库 .clang-format / .clang-tidy / 告警集为准。

> 两份权威来源侧重点不同：Google C++ Style Guide 是公司工程风格（排版、命名，以及对异常/RTTI 等特性的取舍），C++ Core Guidelines 是语言层的安全与所有权规则。二者在异常策略上不一致（Google 默认禁用异常；Core Guidelines 用异常 + RAII 表达错误），这是工程取舍而非普遍好坏，按项目政策选一种。语言语义（UB、生命周期、标准库行为）以 ISO C++ 为准。
>
> 本文件在指针策略上采用比上述来源更严格的默认：**全面禁止裸指针，仅 C API/第三方库/ABI 适配边界例外**；所有权默认 `std::unique_ptr`，`std::shared_ptr` 只在确有共享所有权语义时谨慎使用。

## 1 缩进与行宽

- 空格缩进，默认 2 空格（Google 风格）；禁用 Tab。
- 行长 ≤ 80 列；超长用括号/续行符按最高语法层断开。
- 大括号：函数定义换行另起 `{`；控制语句如 `if`/`for` 大括号与语句同行。
- 指针/引用：类型与 `*`/`&` 之间加空格，即 `T* p`（`*` 靠类型）。命名参数为 `const T& arg`。
- 用 clang-format（.clang-format: Google 预设）统一，不要手写排版。

## 2 命名

文件全部小写下划线（`my_class.cc`/`my_class.h`）；其余对象按下表：

| 对象                                    | 规则                         | 示例                        |
| --------------------------------------- | ---------------------------- | --------------------------- |
| 类型（class/struct/enum/typedef/using） | 每个单词首字母大写，无下划线 | `MyClass`, `GameLoop`       |
| 变量（含局部、成员、形参）              | 小写下划线                   | `table_name`, `buffer_size` |
| 常量（constexpr/const 存储期）          | k 开头 + Camel               | `kDaysInWeek`               |
| 函数                                    | 小写下划线                   | `open_file()`, `set_name()` |
| 命名空间                                | 全小写，用分隔分组           | `my_namespace`, `absl`      |
| 宏（尽量少用）                          | 全大写下划线                 | `MY_MACRO_H_`               |

- 成员变量同样小写下划线，不加 `_` 后缀（Chromium 等风格用尾下划线，不要混用）。

## 3 文件组织

- 头文件自包含，用 `#pragma once` 或 `#ifndef BASE64_H_ / #define ... / #endif` 保护。
- 头文件只放：声明、inline、模板、常量；实现放 `.cc`。`.h/.cc` 成对存在。
- Include 顺序（每段内字母序，段间空行）：
  1) 本文件同名头 → 2) C 库 → 3) C++ 标准库 → 4) 其他库 → 5) 项目头。
- 头文件不做内链；`.cc` 中用匿名命名空间或 `static` 做内链。

## 4 作用域、类型、指针

- 变量在最窄作用域、声明即初始化：`int i = f();` 而非先声明后赋值。
- 用 `int` 处理一般算术；需要固定宽度再用 `int64_t`/`uint32_t`；浮点用 `float`/`double`，禁 `long double`。
- 指针用 `nullptr`，字符用 `'\0'`。`auto` 只在使代码更清晰或安全时用，不为省字。
- **禁止用裸指针表达所有权、借用或成员关系**：拥有用 `std::unique_ptr`，借用用引用/`std::span`/`std::string_view`/`std::reference_wrapper`/`std::optional`，可空或可重绑定的借用才考虑指针。裸指针只允许出现在 C API、第三方库、ABI 等适配边界（如 `c_str()`、`data()`、库回调），并写清生命周期与非空约定。
- 优先 `std::string_view` 代替 `const char*`；优先 `std::optional`/`std::variant` 表达可选/联合。
- 优先 `std::vector`/`std::array`/`std::span`（C++20）而不是裸数组和 `T* + size_t` 对；`enum class` 优先于无作用域 `enum`。
- `std::string_view` / `std::span` 是借用视图：生命周期不得超过被引用的缓冲区。不要返回指向局部 `std::string` 的视图，也不要让成员长期持有指向临时对象的视图。
- 避免未定义行为：越界、读未初始化、有符号溢出、use-after-free、严格别名违规；`reinterpret_cast` 与 `auto` 不能用来隐藏类型问题的判断。

## 5 类与继承

- 数据成员默认 `private`；要暴露用访问器。
- 构造/析构不要调用虚函数；单参构造和转换运算符标 `explicit`。
- 拷贝/移动：不可拷贝就显式 delete；移动语义 `noexcept` 并保证安全。
- 组合优先于继承；非基类标 `final`；虚函数重写一律 `override`。

## 6 函数与参数

- 函数 ≤ ~40 行；醒目优先小函数。单行逻辑例外。
- 只读形参前置，输出形参后置；优先返回值而非输出参数。
- 非虚函数在对默认值确定是常量时才给默认实参；避免因默认实参产生的歧义重载。
- 输入+输出参数用引用 `T&`（或返回新值）；需要转移所有权时用 `std::unique_ptr`，不用裸指针。

## 7 智能指针与 RAII

- 所有权默认 `std::unique_ptr`（用 `std::make_unique` 创建）；只有确实需要多方共享同一对象生命周期时才用 `std::shared_ptr`，并写清共享范围与释放时机。不要用 `shared_ptr` 图省事或规避所有权设计；坚决不用 `auto_ptr`。
- 全局/静态对象避免非平凡析构与动态初始化；能 `constexpr`/`constinit` 的就别放到运行期。
- 资源获取即初始化（RAII），文件/互斥/锁都用 guard 对象；不要手动 `new`/裸 `delete`。

## 8 错误与异常

- 异常策略是项目政策：Google 风格默认禁用异常，用错误码 / `absl::Status` / `std::optional` 表达失败；C++ Core Guidelines 主张构造失败和错误传播用异常 + RAII。同一个代码库只选一种，按仓库既有约定，不要混用。
- 用 `status` / `result` 类型传递可恢复错误，不用异常做常规跳转。
- 宏尽量不用；需常量/枚举/内联函数替代宏若语义等价。

## 9 运算符与 misc

- 二元运算符非成员函数；需相等语义就定义 `operator==`，C++20 用 `operator<=>`。
- 不重载 `&&`/`||`/`,`/一元 `&`/字面量。
- 用 cpplint.py / clang-tidy 检查；修 warning 视为修复缺陷而非装饰。
- 动态检查：ASan/UBSan（`-fsanitize=address,undefined`）与 TSan（与 ASan 分 job 跑）；内存错误和 UB 不能只靠 code review。

## 10 反例（Good / Bad）

```cpp
// Bad：未初始化、原样裸指针、用输出参数
void fill(std::string* out); std::string s; fill(&s);

// Better：返回结果，声明即初始化
std::string s = make_name();           // 或返回值前置参数
auto name = compute_name();            // 清晰且安全
```

```cpp
// Bad：共享所有权滥用 + 全局非平凡析构
static std::shared_ptr<Foo> g_foo = std::make_shared<Foo>();

// Good：函数内临时、合理所有权
Foo make_foo() { return Foo{}; }
```

```cpp
// Bad：裸 new 的所有权、返回指向局部对象的视图、用裸指针表达借用
Foo* make_foo() { return new Foo(); }
std::string_view name() {
  std::string s = "local";
  return s;  // dangling
}
void draw(Canvas* canvas, Widget* widget);

// Good：所有权交给智能指针/容器，借用用引用/视图，边界用法才退回裸指针
std::unique_ptr<Foo> make_foo() { return std::make_unique<Foo>(); }
std::string name() { return "local"; }
std::string_view view_of(const std::string& s) { return s; }
void draw(Canvas& canvas, const Widget& widget);
```

## 11 评审清单

- [ ] 头文件自包含、有包含保护、只放声明与 `inline`/模板
- [ ] include 顺序正确，同名头在最前
- [ ] 命名符合 §2 表格，文件用 snake_case
- [ ] 声明即初始化，`nullptr` 替代 `NULL`/`0`，宽类型按需
- [ ] 单参构造与转换运算符标 `explicit`，重写标 `override`，非基类标 `final`
- [ ] 无裸指针（仅 C API/第三方库/ABI 边界允许，并注明生命周期与非空约定）
- [ ] 所有权默认 `unique_ptr`，`shared_ptr` 只在确有共享所有权语义时使用；无裸 `new`/`delete`
- [ ] `string_view`/`span` 不指向临时对象，也不越过其缓冲区生命周期
- [ ] 错误用 `Status`/`optional`/错误码表达，未用异常做常规控制流；异常策略全仓库一致
- [ ] 二元运算符多为非成员，`operator==` 与 `<=>` 语义一致
- [ ] `clang-format --dry-run`、`clang-tidy`/`cpplint`、ASan/UBSan 测试与构建全绿（真实运行）

> 冲突时裁决顺序：仓库 `.clang-format`/`.clang-tidy`/`cpplint` 配置 > 本文件 > Google C++ Style 原文 / C++ Core Guidelines；ISO C++ 语义与 UB 规则不可违背。
