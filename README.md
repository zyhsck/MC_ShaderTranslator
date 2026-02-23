# Minecraft Shader Translator Mod

一个用于自动翻译Minecraft光影包语言文件的Fabric模组。

## 功能特性

- 🔍 **自动扫描**: 自动扫描指定目录中的光影包ZIP文件
- 🌐 **智能翻译**: 使用Google翻译API将英文翻译为中文
- ⚡ **批量处理**: 支持批量翻译，提高处理效率
- 🔄 **并发处理**: 多线程并发翻译，显著提升处理速度
- 📝 **本地备份**: 自动保存翻译后的语言文件
- 🛡️ **容错机制**: 翻译失败时使用本地词典作为备选方案

## 安装说明

1. 将编译好的JAR文件放入Minecraft的`mods`文件夹
2. 启动游戏，模组会自动开始工作

## 配置选项

### 扫描设置
- `scan_enabled`: 是否启用自动扫描（默认: true）
- `scan_directory`: 光影包扫描目录（默认: `shaderpacks`）
- `output_directory`: 翻译文件输出目录（默认: `translated-shaders`）

### 翻译设置
- `api_url`: 翻译API地址（可选，默认使用Google翻译）
- `batch_size`: 批量翻译大小（默认: 50）
- `max_threads`: 最大线程数（默认: 8）

## 使用方法

### 自动翻译
1. 将光影包ZIP文件放入配置的扫描目录
2. 启动游戏或重新加载资源包
3. 模组会自动扫描并翻译光影包中的语言文件
4. 翻译完成后，文件会保存到输出目录

### 手动触发
在游戏中使用以下命令：
- `/shadertranslator scan` - 手动触发扫描
- `/shadertranslator reload` - 重新加载配置

## 输出文件

翻译后的文件会保存为：`[原文件名]_zh_CN.lang`

例如：
- `BSL_v10.1.1.zip` → `BSL_v10.1.1_zh_CN.lang`

## 支持的光影包

支持任何包含`shaders/lang/en_US.lang`文件的光影包，包括但不限于：
- SEUS (Sonic Ether's Unbelievable Shaders)
- BSL (BSL Shaders)
- Sildur's Vibrant Shaders
- Continuum Shaders
- Chocapic13's Shaders

## 技术特性

### 性能优化
- 使用线程池管理并发翻译任务
- 批量处理减少API调用次数
- 智能错误重试机制

### 翻译质量
- 优先使用Google翻译API
- 内置常用光影术语词典
- 保留原始格式和注释

### 错误处理
- 网络连接失败自动重试
- API限制时自动降级到本地翻译
- 详细的错误日志记录

## 开发信息

### 构建要求
- Java 17+
- Fabric Loader
- Minecraft 1.21

### 构建命令
```bash
./gradlew build
```

### 开发环境
```bash
./gradlew runClient
```

## 配置文件示例

```json
{
  "scan_enabled": true,
  "scan_directory": "shaderpacks",
  "output_directory": "translated-shaders",
  "api_url": "",
  "batch_size": 50,
  "max_threads": 8
}
```

## 故障排除

### 常见问题

**Q: 翻译文件没有生成？**
A: 检查光影包是否包含`shaders/lang/en_US.lang`文件，确认扫描目录配置正确。

**Q: 翻译质量不佳？**
A: 可以配置自定义翻译API，或扩展本地词典。

**Q: 程序运行缓慢？**
A: 调整`batch_size`和`max_threads`参数以适应系统性能。

### 日志查看

翻译过程的详细日志会输出到：
- 游戏控制台
- `logs/latest.log`

## 许可证

本项目采用MIT许可证，详见LICENSE文件。

## 贡献

欢迎提交Issue和Pull Request来改进这个模组。

## 更新日志

### v1.0.0
- 初始版本发布
- 支持自动扫描和翻译光影包
- 多线程并发处理
- 本地词典备选方案