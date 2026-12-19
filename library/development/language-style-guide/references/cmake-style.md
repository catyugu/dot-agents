# CMake（modern / target-based）— 落地细则

Source: <https://cmake.org/cmake/help/latest/>（`cmake-buildsystem(7)`、`file()`、`cmake_minimum_required()`、`cmake-generator-expressions(7)`、`cmake-packages(7)`）
配套：官方 `cmake`；第三方可选 `cmakelang`（`cmake-format` / `cmake-lint`），非官方、不是前置要求。先以仓库的 `CMakeLists.txt`、`cmake/`、CI 脚本和现有构建入口为准。

## 1 适用范围与优先级

- CMake 是构建系统生成器，不是编译器。风格的核心是**用 target 和 usage requirements 表达依赖**，不是整理命令行参数和全局变量。
- 语义以 CMake 官方文档为准；社区指南（如 An Introduction to Modern CMake、Effective Modern CMake）只补充实践，不覆盖官方语义。
- 优先级：仓库现有 `CMakeLists.txt` / `cmake/` / 脚本 / CI > 本文件 > CMake 官方文档（语义不可违背）> 社区指南。
- `cmake_minimum_required()` 放在顶层 `CMakeLists.txt` 最前面、`project()` 之前，并写版本区间：`<min>...<max>`。`min` 是实际用到的最低特性，`max` 是你已经在此范围内测试过的最高版本（不是禁止更高版本）。CMake 4.0 起，策略版本低于 3.5 会直接报错，旧项目要先升级版本声明。
- 不默认引入 `CMakePresets.json`；用 `cmake -S <src> -B <build>` 显式调用，或沿用仓库已有的构建脚本 / CI 入口。
- 不要手写编译器探测和 Makefile，优先用 CMake 的 `Check*` 模块、`find_package()`、toolchain 文件与生成器表达式。

## 2 缩进、行宽与排版

- 2 空格缩进，禁用 Tab。
- 命令名用小写、变量用 `UPPER_SNAKE_CASE`、目标名按 §3。命令名大小写不敏感，小写是通行惯例，全仓一致即可。
- 每行一个命令；参数多时换行，子参数再缩进一级，列表每项一行便于 diff。
- 变量引用默认加引号：`"${var}"`，除非确实要展开成列表参数。CMake 的列表以 `;` 分隔，未加引号的空值、空格和分号都会改变参数个数。
- 条件表达式：变量真值写 `if(VAR)`，字符串比较写 `if("${mode}" STREQUAL "debug")`；**不要写 `if(${VAR})`**，值里有分号/空串时会变成多个参数。
- 不要手工对齐参数，也不要手工拼接编译命令；按配置/编译器/平台区分的 flags 用生成器表达式（`$<$<CONFIG:Debug>:...>`、`$<$<CXX_COMPILER_ID:MSVC>:...>`）。
- CMake 没有官方 formatter。仓库有 `cmake-format` 就按其配置，否则匹配邻近代码；不要为了格式引入新依赖。

## 3 命名

| 对象                 | 规则                                              | 示例                           |
| -------------------- | ------------------------------------------------- | ------------------------------ |
| 文件                 | `CMakeLists.txt`（固定）；模块 `snake_case.cmake` | `CMakeLists.txt`, `deps.cmake` |
| target               | 有意义且全项目唯一；仓库统一一种风格              | `app_core`, `MyLibCore`        |
| 对外/可导出的 target | 带命名空间                                        | `MyLib::core`                  |
| 变量 / 缓存 / option | `UPPER_SNAKE_CASE`，项目私有项加项目前缀          | `MYLIB_BUILD_TESTS`            |
| 函数 / 宏            | `snake_case`，模块前缀                            | `mylib_add_library()`          |
| 属性                 | 用官方属性名，不自造全局变量                      | `CXX_STANDARD`                 |

- 布尔 option 用正面命名（`MYLIB_BUILD_TESTS`），可选功能默认 `OFF`。
- 缓存变量和 option 加项目前缀，避免与别的项目或下游冲突。
- 不要用 `data`、`utils` 这类无信息的目标名；名字表达它负责的模块或产物。

## 4 文件与模块组织

- 顶层 `CMakeLists.txt` 只做：`cmake_minimum_required()` → `project()` → 少量全局设置 → `add_subdirectory()`。每个子目录自己的 `CMakeLists.txt` 只定义该目录的 target。
- `project()` 只在顶层调用；子目录里用 `CMAKE_CURRENT_SOURCE_DIR` / `PROJECT_SOURCE_DIR`，**不要用 `CMAKE_SOURCE_DIR` / `CMAKE_BINARY_DIR` 假定自己就是顶层**。子项目确实要能独立构建时才在子目录再调用 `project()`。
- 可复用的函数/模块放 `cmake/` 下的 `.cmake` 文件，用 `include_guard(GLOBAL)` 防止重复包含。`include()` 只用于 `.cmake` 模块，不用于另一个 `CMakeLists.txt`，也不要把 `include()` 当传递变量的接口。
- 源文件**显式列出**，不用 `file(GLOB)` / `file(GLOB_RECURSE)` 收集源码：官方明确不推荐（新增文件时构建系统无法知道要重新配置）。`CONFIGURE_DEPENDS` 只是缓解，不是推荐做法。新增源文件就改 `CMakeLists.txt`。
- out-of-source 构建：`cmake -S . -B build`；`build/` 不提交。
- 语言标准用 `target_compile_features(<t> PUBLIC cxx_std_17)` 或 `CMAKE_CXX_STANDARD`（全仓统一），不要手工加 `-std=c++17` 这类跨编译器不一致的 flag。C 同理用 `c_std_*`。用 `CMAKE_CXX_STANDARD` 时同时设 `CMAKE_CXX_STANDARD_REQUIRED ON` 与 `CMAKE_CXX_EXTENSIONS OFF`，避免旧编译器降级或编译器扩展静默生效。
- `project(Name VERSION x.y.z LANGUAGES C CXX)` 显式声明语言；不需要的语言不要列进去。

## 5 目标与依赖（使用要求）

- 所有编译/链接需求挂在具体 target 上：
  - `target_include_directories()`
  - `target_compile_definitions()`
  - `target_compile_options()`
  - `target_compile_features()`
  - `target_sources()`
  - `target_link_libraries()`
  - `target_link_options()`
- 作用域语义（官方定义）：
  - `PRIVATE`：只影响本 target 的构建（`.cpp` 内部使用）。
  - `PUBLIC`：本 target 自己用，并传播给链接它的下游。
  - `INTERFACE`：本 target 不编译源码，只把要求给下游（header-only / interface library）。
- **不要用目录级命令**：`include_directories()`、`link_directories()`、`add_definitions()`、`add_compile_options()`、`link_libraries()` 会泄漏到同目录及子目录的所有 target，难以追踪。
- 依赖用 `target_link_libraries(app PRIVATE lib)` 表达；不要用 `add_dependencies()` 给链接顺序兜底（这只用于纯生成步骤之间的顺序）。
- **链接你直接用的库**：只列本 target 直接使用的依赖；传递依赖交给 CMake 传播，不要重复链一遍。
- 用 imported/alias target，不用路径和变量：`find_package(fmt CONFIG REQUIRED)` 之后 `target_link_libraries(app PRIVATE fmt::fmt)`；不要 `include_directories(${FOO_INCLUDE_DIRS})` + `${FOO_LIBRARIES}`。
- 自己库对应下游提供的接口用 `add_library(MyLib::core ALIAS mylib_core)`；要安装导出的目标用 `install(EXPORT ... NAMESPACE MyLib::)` + `EXPORT_NAME`，不要直接把内部名字暴露给使用者。
- 可安装 target 的 include 目录区分构建树与安装树：

  ```cmake
  target_include_directories(mylib
    PUBLIC
      "$<BUILD_INTERFACE:${CMAKE_CURRENT_SOURCE_DIR}/include>"
      "$<INSTALL_INTERFACE:include>"
  )
  ```

- 构建类型：single-config 生成器没有默认的 `CMAKE_BUILD_TYPE`（空值等于无优化）。在调用命令或 CI 里显式给 `-DCMAKE_BUILD_TYPE=Release`，不要在项目里默默强改用户的选择。multi-config 生成器用 `$<CONFIG>` 区分。
- header-only 用 `add_library(foo INTERFACE)` + `target_include_directories(foo INTERFACE ...)`。
- 一个 target 只使用自己真正需要的接口；公共头里出现第三方的类型，才把它的 include/依赖放进 `PUBLIC`/`INTERFACE`。

## 6 函数与 API（CMake 的函数/宏）

- 可复用逻辑写成 `function()`：有自己的作用域，不污染调用方。`macro()` 是文本替换，变量会泄漏到调用方作用域，除确有必要（如包装一个需要输出变量的命令）外不用。
- 关键字参数用 `cmake_parse_arguments(PARSE_ARGV <n> ...)` 解析（只可在 `function()` 内使用），它保留空参数和带空格的参数；不要手写 `${ARGN}` 下标。
- 函数内 `set()` 默认只影响函数作用域。要回传结果就显式 `set(... PARENT_SCOPE)`，或让调用方传输出变量名；不要依赖隐式全局变量。
- 不要在函数或宏里 `set()` 一个调用方可能也在用的通用变量名（`SOURCES`、`INCLUDE_DIRS` 等）。
- 不要提前造一个「万能 `add_my_project()` 框架」；只提取真正重复、语义清晰的 helper。
- 模块（`.cmake`）文档写清前提、暴露的变量和 target；模块不要以副作用方式改全局状态。

## 7 错误处理与配置边界

- 必需依赖用 `find_package(<pkg> REQUIRED)`；可选依赖用 `find_package(<pkg>)` 后检查 `<pkg>_FOUND`，并明确禁用对应功能或报错，不要悄悄带着半成品继续。
- `execute_process()` 不会自动把非零退出码变成错误：必须检查 `RESULT_VARIABLE`，需要时同时取 `ERROR_VARIABLE`，非零时 `message(FATAL_ERROR ...)`。
- `file(DOWNLOAD ...)` 检查 `STATUS`（和 `LOG`）；`FetchContent` / `ExternalProject` 固定 `GIT_TAG`（优先 commit）或版本，不要指向会漂移的分支。
- 配置失败用 `message(FATAL_ERROR "可操作的说明")`；可恢复/提示用 `WARNING` / `STATUS`；不要刷屏式 `message(STATUS)`。
- 不要用 `cmake_policy(SET CMPxxxx OLD)` 掩盖策略告警；升级 `cmake_minimum_required()` 或按官方迁移说明改代码。
- CMake 里只做构建期决策，不做运行时业务逻辑和输入校验；运行时的错误由程序自己处理。
- `if()` 不做命令成败判断：CMake 内建命令失败通常会直接报错，外部进程的结果必须自己查（见上）。

## 8 构建、安装与验证

- 基本命令（按需组合）：

  ```text
  cmake -S . -B build -DCMAKE_BUILD_TYPE=Debug
  cmake --build build --parallel
  ctest --test-dir build --output-on-failure
  cmake --install build --prefix <prefix>
  ```

  multi-config 生成器用 `cmake --build build --config Release`；`ctest` 加 `-C Release`。

- 测试：`include(CTest)` + `add_test(NAME <name> COMMAND <target>)`；用 `BUILD_TESTING` option 或项目自己的 `*_BUILD_TESTS` 控制，默认不编测试。
- 依赖：优先 `find_package()` 的 imported target；确实需要随源码构建时用 `FetchContent`（`FetchContent_MakeAvailable`，固定版本），不要自己写下载脚本。能使用系统包管理或 vcpkg/Conan 的项目按仓库既有约定。
- 安装/导出：`install(TARGETS ... EXPORT ...)`、`install(EXPORT ... NAMESPACE Foo:: FILE ...)`、`configure_package_config_file()` 与 `write_basic_package_version_file()` 生成包配置；只导出公共接口。
- Sanitizer / 警告 / 调试 flags 用 `target_compile_options()` / `target_link_options()` 加生成器表达式，并用 `PRIVATE` 控制不外泄到下游；不要改全局 `CMAKE_CXX_FLAGS`。
- 为 clangd/IDE 打开 `set(CMAKE_EXPORT_COMPILE_COMMANDS ON)`（仅对支持的生成器有效）。
- CI 至少验证：干净目录 configure → build → ctest；改 CMake 后要在干净目录重跑，避免旧缓存掩盖问题。
- 只认工具输出：不要用「本机配好了」代替干净构建和测试结果。

## 9 注释与文档

- 注释讲 why：平台限制、必须的生成步骤、为什么某个依赖是 `PUBLIC`、为什么忽略某个警告。不要复述命令名。
- 可复用模块和函数在文件头写用法与参数；`message(STATUS)` 不是文档。
- 不写大段注释解释普通配置；配置意图应落在 target 和命令上。
- 版本约束（`cmake_minimum_required` 区间、FetchContent 的 commit）本身就是可读的约束说明，必要时在旁注写原因。

## 10 反例（Good / Bad）

```cmake
# Bad：旧版本声明、全局 include、全局 flags、GLOB、硬编码库路径
cmake_minimum_required(VERSION 2.8)
project(app)
include_directories(include)
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O2 -Wall")
file(GLOB SOURCES "src/*.cpp")
add_executable(app ${SOURCES})
target_link_libraries(app /opt/foo/libfoo.a)
```

```cmake
# Good：版本区间、显式源文件、target 级接口、按名字链接
cmake_minimum_required(VERSION 3.16...3.28)
project(app VERSION 1.0.0 LANGUAGES CXX)

add_library(app_core STATIC
  src/core.cpp
  src/util.cpp
)
target_include_directories(app_core PUBLIC include)
target_compile_features(app_core PUBLIC cxx_std_17)

add_executable(app src/main.cpp)
target_link_libraries(app PRIVATE app_core)
```

```cmake
# Bad：库把只在 .cpp 里用到的依赖暴露给所有下游
add_library(net STATIC src/net.cpp)
target_link_libraries(net PUBLIC OpenSSL::SSL)

# Good：实现细节保持 PRIVATE，只有公共头真正需要时才 PUBLIC/INTERFACE
add_library(net STATIC src/net.cpp)
target_link_libraries(net PRIVATE OpenSSL::SSL)
```

```cmake
# Bad：未加引号的变量进入 if，空串/分号列表会改变参数
if(${BUILD_TESTS})

# Good：判断变量本身，或比较字符串
if(BUILD_TESTS)
if("${build_mode}" STREQUAL "static")
```

```cmake
# Bad：忽略外部进程失败
execute_process(COMMAND ${Python_EXECUTABLE} generate.py)

# Good：检查结果并给出可操作的错误
execute_process(
  COMMAND ${Python_EXECUTABLE} ${CMAKE_CURRENT_SOURCE_DIR}/generate.py
  RESULT_VARIABLE generate_result
  ERROR_VARIABLE generate_error
)
if(NOT generate_result EQUAL 0)
  message(FATAL_ERROR "generate.py failed: ${generate_error}")
endif()
```

## 11 评审清单

- [ ] 顶层第一个命令是带版本区间的 `cmake_minimum_required()`，`project()` 只在顶层
- [ ] 只用 target 级命令，作用域 `PRIVATE`/`PUBLIC`/`INTERFACE` 语义正确
- [ ] 没有目录级全局 `include_directories` / `add_definitions` / `add_compile_options` / `link_directories`
- [ ] 源码显式列出，没有用 `file(GLOB)` 收集源码
- [ ] 链接的是 target 名（imported/alias），不是路径或变量；只链直接使用的库
- [ ] 语言标准用 `target_compile_features` / 标准变量，flags 不进全局 `CMAKE_*_FLAGS`
- [ ] `find_package` 的必需/可选语义明确，`execute_process` / 下载检查了结果
- [ ] out-of-source 构建，构建目录不提交，CI 在干净目录跑通
- [ ] 可安装目标只导出公共接口，include 目录区分构建树与安装树
- [ ] 没有默认引入 `CMakePresets.json`，命令入口与仓库已有脚本一致
- [ ] 干净目录下 configure、build、ctest 全部真实通过

> 冲突时裁决顺序：仓库现有 `CMakeLists.txt`/脚本/CI > 本文件 > CMake 官方文档（语义不可违背）> 社区 Modern CMake 指南。
