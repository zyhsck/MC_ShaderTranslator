package com.example.shadertranslator;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import java.net.*;
import java.net.URLEncoder;
import com.google.gson.*;

public class ShaderScanner {

    private static final ExecutorService executor = Executors.newFixedThreadPool(8);
    private static final int BATCH_SIZE = 50;
    private static final int THREADS = 8;

    public static void setApi(String apiUrl) {
        System.out.println("[ShaderTranslator] API URL已更新为: " + apiUrl);
    }

    public static List<File> scan() {
        if (!Config.isScanEnabled()) {
            System.out.println("[ShaderTranslator] 扫描功能已禁用");
            return new ArrayList<>();
        }
        
        File dir = new File(Config.getScanDirectory());
        if (!dir.exists()) {
            System.out.println("[ShaderTranslator] 扫描目录不存在: " + dir.getAbsolutePath());
            return new ArrayList<>();
        }
        
        List<File> list = new ArrayList<>();
        System.out.println("[ShaderTranslator] 开始扫描目录: " + dir.getAbsolutePath());

        for (File f : Objects.requireNonNull(dir.listFiles())) {
            if (f.getName().endsWith(".zip")) {
                list.add(f);
                processShaderPack(f);
            }
        }
        return list;
    }

    private static void processShaderPack(File zipFile) {
        System.out.println("[ShaderTranslator] 开始处理光影包: " + zipFile.getName());
        System.out.println("[ShaderTranslator] 文件路径: " + zipFile.getAbsolutePath());
        System.out.println("[ShaderTranslator] 文件大小: " + zipFile.length() + " 字节");
        System.out.println("[ShaderTranslator] 文件可读: " + zipFile.canRead());

        try (ZipFile zip = new ZipFile(zipFile)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            boolean foundLangFile = false;

            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                
                if (name.equals("shaders/lang/en_US.lang")) {
                    foundLangFile = true;
                    System.out.println("[ShaderTranslator] 找到语言文件: " + name);
                    processLanguageFile(zip, entry, zipFile);
                    break;
                }
            }

            if (!foundLangFile) {
                System.out.println("[ShaderTranslator] 未找到 shaders/lang/en_US.lang 文件");
            }

        } catch (Exception e) {
            System.err.println("[ShaderTranslator] 处理ZIP文件时出错: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static void processLanguageFile(ZipFile zip, ZipEntry entry, File zipFile) {
        try (InputStream is = zip.getInputStream(entry);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }

            System.out.println("[ShaderTranslator] 读取到 " + lines.size() + " 行内容");
            
            List<String> translatedLines = translateLines(lines);
            writeTranslatedFile(zipFile, translatedLines);
            
        } catch (Exception e) {
            System.err.println("[ShaderTranslator] 处理语言文件时出错: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static List<String> translateLines(List<String> lines) {
        System.out.println("[ShaderTranslator] 开始翻译 " + lines.size() + " 行内容");
        
        List<String> textsToTranslate = new ArrayList<>();
        List<Integer> textIndexes = new ArrayList<>();
        
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.trim().isEmpty() || line.startsWith("#")) {
                continue;
            }
            
            String[] parts = line.split("=", 2);
            if (parts.length == 2) {
                String text = parts[1].trim();
                if (!text.isEmpty() && !text.startsWith("#")) {
                    textsToTranslate.add(text);
                    textIndexes.add(i);
                }
            }
        }
        
        System.out.println("[ShaderTranslator] 需要翻译的条目: " + textsToTranslate.size());
        
        if (textsToTranslate.isEmpty()) {
            return new ArrayList<>(lines);
        }
        
        List<List<String>> batches = new ArrayList<>();
        for (int i = 0; i < textsToTranslate.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, textsToTranslate.size());
            batches.add(textsToTranslate.subList(i, end));
        }
        
        System.out.println("[ShaderTranslator] 分为 " + batches.size() + " 个批次，每批最多 " + BATCH_SIZE + " 条");
        
        List<String> translatedTexts = new ArrayList<>(Collections.nCopies(textsToTranslate.size(), (String)null));
        List<Future<List<String>>> futures = new ArrayList<>();
        
        for (int i = 0; i < batches.size(); i++) {
            final int batchIndex = i;
            final List<String> batch = batches.get(i);
            
            Future<List<String>> future = executor.submit(() -> {
                try {
                    System.out.println("[ShaderTranslator] 开始翻译批次 " + (batchIndex + 1) + "/" + batches.size());
                    List<String> batchResult = translateBatch(batch);
                    System.out.println("[ShaderTranslator] 完成批次 " + (batchIndex + 1) + "/" + batches.size());
                    return batchResult;
                } catch (Exception e) {
                    System.err.println("[ShaderTranslator] 批次 " + (batchIndex + 1) + " 翻译失败: " + e.getMessage());
                    return new ArrayList<>(batch);
                }
            });
            futures.add(future);
        }
        
        int completedBatches = 0;
        for (Future<List<String>> future : futures) {
            try {
                List<String> batchResult = future.get();
                int batchIndex = completedBatches;
                int startIndex = batchIndex * BATCH_SIZE;
                
                for (int i = 0; i < batchResult.size(); i++) {
                    int globalIndex = startIndex + i;
                    if (globalIndex < translatedTexts.size()) {
                        translatedTexts.set(globalIndex, batchResult.get(i));
                    }
                }
                
                completedBatches++;
                System.out.println("[ShaderTranslator] 翻译进度: " + completedBatches + "/" + batches.size() + " 批次");
                
            } catch (Exception e) {
                System.err.println("[ShaderTranslator] 获取翻译结果失败: " + e.getMessage());
                completedBatches++;
            }
        }
        
        List<String> translatedLines = new ArrayList<>(lines);
        for (int i = 0; i < textIndexes.size(); i++) {
            int lineIndex = textIndexes.get(i);
            String originalLine = lines.get(lineIndex);
            String translatedText = translatedTexts.get(i);
            
            if (translatedText != null) {
                String[] parts = originalLine.split("=", 2);
                if (parts.length == 2) {
                    String key = parts[0].trim();
                    translatedLines.set(lineIndex, key + "=" + translatedText);
                }
            }
        }
        
        System.out.println("[ShaderTranslator] 翻译完成，共处理 " + textsToTranslate.size() + " 个条目");
        return translatedLines;
    }
    
    private static List<String> translateBatch(List<String> batch) {
        List<String> results = new ArrayList<>();
        
        try {
            String joinedText = String.join("\n", batch);
            String translatedJoined = googleTranslate(joinedText);
            String[] translatedParts = translatedJoined.split("\n");
            
            if (translatedParts.length == batch.size()) {
                for (String part : translatedParts) {
                    results.add(part.trim());
                }
                return results;
            }
        } catch (Exception e) {
            System.err.println("[ShaderTranslator] 批量翻译失败，逐个翻译: " + e.getMessage());
        }
        
        for (String text : batch) {
            try {
                String translated = googleTranslate(text);
                results.add(translated);
            } catch (Exception e) {
                System.err.println("[ShaderTranslator] 单个翻译失败，使用本地翻译: " + text);
                results.add(translateLocally(text));
            }
        }
        
        return results;
    }
    
    private static String googleTranslate(String text) throws Exception {
        String apiUrl = "https://translate.googleapis.com/translate_a/single";
        String params = "client=gtx&sl=en&tl=zh-CN&dt=t&q=" + URLEncoder.encode(text, "UTF-8");
        
        URL url = new URL(apiUrl + "?" + params);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod("GET");
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            
            return parseGoogleTranslateResponse(response.toString());
        } finally {
            conn.disconnect();
        }
    }
    
    private static String parseGoogleTranslateResponse(String response) {
        try {
            // 使用JsonParser解析Google翻译API响应
            JsonElement jsonElement = JsonParser.parseString(response);
            if (jsonElement.isJsonArray()) {
                JsonArray mainArray = jsonElement.getAsJsonArray();
                if (mainArray.size() > 0 && mainArray.get(0).isJsonArray()) {
                    JsonArray translationsArray = mainArray.get(0).getAsJsonArray();
                    StringBuilder result = new StringBuilder();
                    
                    for (JsonElement element : translationsArray) {
                        if (element.isJsonArray()) {
                            JsonArray translationArray = element.getAsJsonArray();
                            if (translationArray.size() > 0) {
                                String translatedText = translationArray.get(0).getAsString();
                                if (!translatedText.trim().isEmpty()) {
                                    if (result.length() > 0) {
                                        result.append(" ");
                                    }
                                    result.append(translatedText);
                                }
                            }
                        }
                    }
                    
                    String translation = result.toString().trim();
                    if (!translation.isEmpty()) {
                        return translation;
                    }
                }
            }
            
            throw new Exception("无法解析翻译响应");
            
        } catch (Exception e) {
            System.err.println("[ShaderTranslator] 解析Google翻译响应失败: " + e.getMessage());
            // 如果JSON解析失败，尝试简单的字符串解析作为备选
            try {
                if (response.contains("\"")) {
                    String[] parts = response.split("\"");
                    for (int i = 1; i < parts.length; i += 2) {
                        String text = parts[i].trim();
                        if (!text.isEmpty() && !text.matches(".*[a-zA-Z].*")) {
                            return text;
                        }
                    }
                }
            } catch (Exception ex) {
                System.err.println("[ShaderTranslator] 备选解析也失败: " + ex.getMessage());
            }
            throw new RuntimeException("翻译响应解析失败", e);
        }
    }

    private static String translateLocally(String text) {
        // 光影包专用翻译词典
        Map<String, String> translations = new HashMap<>();
        
        // 基础选项
        translations.put("Minimum", "最低");
        translations.put("Low", "低");
        translations.put("Medium", "中等");
        translations.put("High", "高");
        translations.put("Ultra", "极高");
        translations.put("Very Low", "极低");
        translations.put("Very High", "非常高");
        translations.put("Balanced", "平衡");
        translations.put("Soft", "柔和");
        translations.put("Sharp", "锐利");
        translations.put("Very Soft", "非常柔和");
        translations.put("Very Sharp", "非常锐利");
        
        // 光影相关术语
        translations.put("Shadow", "阴影");
        translations.put("Shadows", "阴影");
        translations.put("Lighting", "光照");
        translations.put("Light", "光");
        translations.put("Ambient", "环境光");
        translations.put("Occlusion", "遮蔽");
        translations.put("Ambient Occlusion", "环境光遮蔽");
        translations.put("AO", "环境光遮蔽");
        translations.put("Realtime", "实时");
        translations.put("Dynamic", "动态");
        translations.put("Shadowmap", "阴影贴图");
        translations.put("Shadow Distance", "阴影距离");
        translations.put("Shadow Resolution", "阴影分辨率");
        translations.put("Shadow Quality", "阴影质量");
        translations.put("Shadow Filtering", "阴影过滤");
        translations.put("Colored Shadow", "彩色阴影");
        translations.put("Entity Shadow", "实体阴影");
        translations.put("Block Entity Shadow", "方块实体阴影");
        translations.put("Vegetation Shadow", "植被阴影");
        translations.put("Cloud Shadow", "云影");
        translations.put("LOD Shadow", "细节层次阴影");
        translations.put("Pixel Locked Shadows", "像素锁定阴影");
        translations.put("Fake Shadow Falloff", "假阴影衰减");
        
        // 材质相关
        translations.put("Material", "材质");
        translations.put("Specular", "镜面反射");
        translations.put("Reflections", "反射");
        translations.put("Normals", "法线");
        translations.put("Parallax", "视差");
        translations.put("Emissive", "发光");
        translations.put("Transparency", "透明度");
        translations.put("Roughness", "粗糙度");
        translations.put("Metallic", "金属度");
        
        // 环境效果
        translations.put("Environment", "环境");
        translations.put("Clouds", "云");
        translations.put("Fog", "雾");
        translations.put("Fog Density", "雾密度");
        translations.put("Height Fog", "高度雾");
        translations.put("Vanilla Fog", "原版雾");
        translations.put("Sky", "天空");
        translations.put("Skybox", "天空盒");
        translations.put("Water", "水");
        translations.put("Water Color", "水颜色");
        translations.put("Water Waves", "水波");
        translations.put("Water Reflection", "水面反射");
        translations.put("Water Refraction", "水面折射");
        translations.put("Weather", "天气");
        translations.put("Rain", "雨");
        translations.put("Snow", "雪");
        translations.put("Aurora", "极光");
        translations.put("Atmosphere", "大气");
        translations.put("Dimension", "维度");
        translations.put("Nether", "下界");
        translations.put("End", "末地");
        
        // 颜色相关
        translations.put("Color", "颜色");
        translations.put("Color Grading", "颜色分级");
        translations.put("Tonemap", "色调映射");
        translations.put("Exposure", "曝光");
        translations.put("Saturation", "饱和度");
        translations.put("Desaturation", "去饱和度");
        translations.put("Brightness", "亮度");
        translations.put("Contrast", "对比度");
        translations.put("Tint", "色调");
        translations.put("Red Channel", "红色通道");
        translations.put("Green Channel", "绿色通道");
        translations.put("Blue Channel", "蓝色通道");
        
        // 动画和效果
        translations.put("Animation", "动画");
        translations.put("Animations", "动画");
        translations.put("Animation Speed", "动画速度");
        translations.put("Particles", "粒子");
        translations.put("Particle Effects", "粒子效果");
        translations.put("Volumetric", "体积");
        translations.put("Volumetric Lighting", "体积光照");
        translations.put("Volumetric Fog", "体积雾");
        translations.put("Light Shaft", "光轴");
        translations.put("Light Shafts", "光轴");
        translations.put("God Rays", "上帝之光");
        translations.put("Bloom", "辉光");
        translations.put("Bloom Effect", "辉光效果");
        translations.put("Motion Blur", "动态模糊");
        translations.put("Depth of Field", "景深");
        translations.put("DOF", "景深");
        
        // 相机相关
        translations.put("Camera", "相机");
        translations.put("Field of View", "视野");
        translations.put("FOV", "视野");
        
        // 抗锯齿
        translations.put("Anti-aliasing", "抗锯齿");
        translations.put("Antialiasing", "抗锯齿");
        translations.put("FXAA", "快速近似抗锯齿");
        translations.put("TAA", "时间抗锯齿");
        translations.put("MSAA", "多重采样抗锯齿");
        
        // 性能相关
        translations.put("Performance", "性能");
        translations.put("Quality", "质量");
        translations.put("FPS", "帧率");
        translations.put("Frame Rate", "帧率");
        translations.put("VSync", "垂直同步");
        translations.put("Vertical Sync", "垂直同步");
        
        // 方块光照
        translations.put("Blocklight", "方块光");
        translations.put("Multi-Colored Blocklight", "多色方块光");
        translations.put("Blocklight Color", "方块光颜色");
        translations.put("Blocklight Fog", "方块光雾");
        translations.put("Dynamic Handlight", "动态手电筒");
        
        // 配置相关
        translations.put("Option", "选项");
        translations.put("Options", "选项");
        translations.put("Setting", "设置");
        translations.put("Settings", "设置");
        translations.put("Config", "配置");
        translations.put("Configuration", "配置");
        translations.put("Profile", "配置文件");
        translations.put("Profiles", "配置文件");
        translations.put("Preset", "预设");
        translations.put("Presets", "预设");
        translations.put("Screen", "屏幕");
        translations.put("Screens", "屏幕");
        translations.put("Menu", "菜单");
        translations.put("Interface", "界面");
        
        // 时间相关
        translations.put("Morning", "早晨");
        translations.put("Day", "白天");
        translations.put("Evening", "傍晚");
        translations.put("Night", "夜晚");
        translations.put("Dawn", "黎明");
        translations.put("Dusk", "黄昏");
        translations.put("Sunrise", "日出");
        translations.put("Sunset", "日落");
        translations.put("Sun Path", "太阳路径");
        translations.put("Sun Path Rotation", "太阳路径旋转");
        translations.put("Moon Path", "月亮路径");
        
        // 生物群系
        translations.put("Biome", "生物群系");
        translations.put("Cold Biomes", "寒冷生物群系");
        translations.put("Desert", "沙漠");
        translations.put("Mesa", "恶地");
        translations.put("Swamp", "沼泽");
        translations.put("Mushroom Island", "蘑菇岛");
        translations.put("Savanna", "热带草原");
        translations.put("Jungle", "丛林");
        translations.put("Nether Wastes", "下界荒地");
        translations.put("Soul Sand Valley", "灵魂沙峡谷");
        translations.put("Crimson Forest", "绯红森林");
        translations.put("Warped Forest", "诡异森林");
        translations.put("Basalt Deltas", "玄武岩三角洲");
        
        // 技术术语
        translations.put("Method", "方法");
        translations.put("Mode", "模式");
        translations.put("Type", "类型");
        translations.put("Style", "风格");
        translations.put("Filter", "过滤器");
        translations.put("Filtering", "过滤");
        translations.put("Strength", "强度");
        translations.put("Factor", "因子");
        translations.put("Level", "等级");
        translations.put("Amount", "数量");
        translations.put("Power", "功率");
        translations.put("Intensity", "强度");
        translations.put("Radius", "半径");
        translations.put("Distance", "距离");
        translations.put("Range", "范围");
        translations.put("Size", "大小");
        translations.put("Scale", "缩放");
        translations.put("Offset", "偏移");
        translations.put("Bias", "偏置");
        translations.put("Threshold", "阈值");
        translations.put("Limit", "限制");
        translations.put("Minimum", "最小值");
        translations.put("Maximum", "最大值");
        translations.put("Value", "值");
        translations.put("Speed", "速度");
        translations.put("Rate", "速率");
        translations.put("Frequency", "频率");
        translations.put("Period", "周期");
        translations.put("Duration", "持续时间");
        translations.put("Delay", "延迟");
        translations.put("Interval", "间隔");
        translations.put("Step", "步骤");
        translations.put("Phase", "相位");
        translations.put("Angle", "角度");
        translations.put("Rotation", "旋转");
        translations.put("Direction", "方向");
        translations.put("Position", "位置");
        translations.put("Location", "位置");
        translations.put("Coordinate", "坐标");
        translations.put("Axis", "轴");
        translations.put("Plane", "平面");
        translations.put("Normal", "法线");
        translations.put("Tangent", "切线");
        translations.put("Vector", "向量");
        translations.put("Matrix", "矩阵");
        translations.put("Transform", "变换");
        translations.put("Projection", "投影");
        translations.put("Viewport", "视口");
        translations.put("Clip", "裁剪");
        translations.put("Culling", "剔除");
        translations.put("Occlusion", "遮蔽");
        translations.put("Frustum", "视锥体");
        
        // 状态和控制
        translations.put("Enabled", "启用");
        translations.put("Disabled", "禁用");
        translations.put("On", "开启");
        translations.put("Off", "关闭");
        translations.put("Active", "激活");
        translations.put("Inactive", "非激活");
        translations.put("Enable", "启用");
        translations.put("Disable", "禁用");
        translations.put("Turn On", "开启");
        translations.put("Turn Off", "关闭");
        translations.put("Activate", "激活");
        translations.put("Deactivate", "停用");
        translations.put("Toggle", "切换");
        translations.put("Switch", "切换");
        translations.put("Select", "选择");
        translations.put("Choose", "选择");
        translations.put("Apply", "应用");
        translations.put("Reset", "重置");
        translations.put("Default", "默认");
        translations.put("Automatic", "自动");
        translations.put("Manual", "手动");
        translations.put("Custom", "自定义");
        translations.put("User", "用户");
        translations.put("System", "系统");
        
        // 其他常用词
        translations.put("About", "关于");
        translations.put("Info", "信息");
        translations.put("Information", "信息");
        translations.put("Details", "详情");
        translations.put("Description", "描述");
        translations.put("Comment", "注释");
        translations.put("Note", "说明");
        translations.put("Warning", "警告");
        translations.put("Error", "错误");
        translations.put("Debug", "调试");
        translations.put("Test", "测试");
        translations.put("Advanced", "高级");
        translations.put("Basic", "基础");
        translations.put("Simple", "简单");
        translations.put("Complex", "复杂");
        translations.put("Extra", "额外");
        translations.put("Extras", "额外功能");
        translations.put("Additional", "附加");
        translations.put("Optional", "可选");
        translations.put("Required", "必需");
        translations.put("Recommended", "推荐");
        translations.put("Experimental", "实验性");
        translations.put("Beta", "测试版");
        translations.put("Alpha", "预览版");
        translations.put("Release", "正式版");
        translations.put("Version", "版本");
        translations.put("Update", "更新");
        translations.put("Upgrade", "升级");
        translations.put("Install", "安装");
        translations.put("Remove", "移除");
        translations.put("Delete", "删除");
        translations.put("Clear", "清除");
        translations.put("Clean", "清理");
        translations.put("Refresh", "刷新");
        translations.put("Reload", "重新加载");
        translations.put("Restart", "重启");
        translations.put("Start", "开始");
        translations.put("Stop", "停止");
        translations.put("Pause", "暂停");
        translations.put("Resume", "恢复");
        translations.put("Continue", "继续");
        translations.put("Finish", "完成");
        translations.put("End", "结束");
        translations.put("Exit", "退出");
        translations.put("Quit", "退出");
        translations.put("Cancel", "取消");
        translations.put("Confirm", "确认");
        translations.put("Accept", "接受");
        translations.put("Reject", "拒绝");
        translations.put("Allow", "允许");
        translations.put("Deny", "拒绝");
        translations.put("OK", "确定");
        translations.put("Yes", "是");
        translations.put("No", "否");
        
        // 单位
        translations.put("chunks", "区块");
        translations.put("chunk", "区块");
        translations.put("blocks", "方块");
        translations.put("block", "方块");
        translations.put("meters", "米");
        translations.put("meter", "米");
        translations.put("seconds", "秒");
        translations.put("second", "秒");
        translations.put("minutes", "分钟");
        translations.put("minute", "分钟");
        translations.put("hours", "小时");
        translations.put("hour", "小时");
        translations.put("percent", "百分比");
        translations.put("%", "百分比");
        translations.put("K", "K");
        translations.put("0.5K", "0.5K");
        translations.put("1K", "1K");
        translations.put("1.5K", "1.5K");
        translations.put("2K", "2K");
        translations.put("3K", "3K");
        translations.put("4K", "4K");
        translations.put("8K", "8K");
        
        // 特殊组合
        translations.put("Half Lambert", "半兰伯特");
        translations.put("Light Direction", "光线方向");
        translations.put("Surface Normal", "表面法线");
        translations.put("Shadow Bias", "阴影偏置");
        translations.put("Shadow Bias Mode", "阴影偏置模式");
        translations.put("AO Method", "环境光遮蔽方法");
        translations.put("AO Strength", "环境光遮蔽强度");
        translations.put("Vanilla AO Strength", "原版环境光遮蔽强度");
        translations.put("Desaturation Factor", "去饱和因子");
        translations.put("Blocklight Fog Strength", "方块光雾强度");
        translations.put("Blocklight Distance", "方块光距离");
        translations.put("Minimum Light", "最小光照");
        translations.put("Light Color", "光照颜色");
        translations.put("Ambient Color", "环境光颜色");
        translations.put("Sky Color", "天空颜色");
        translations.put("Fog Color", "雾颜色");
        translations.put("Weather Color", "天气颜色");
        translations.put("Aurora Color", "极光颜色");
        translations.put("Low Section Color", "低段颜色");
        translations.put("High Section Color", "高段颜色");
        translations.put("Dimension Color", "维度颜色");
        translations.put("Nether Color", "下界颜色");
        translations.put("End Color", "末地颜色");
        translations.put("More Shadow Config", "更多阴影配置");
        translations.put("Ambient Occlusion Config", "环境光遮蔽配置");
        translations.put("Colored Blocklight Config", "彩色方块光配置");
        translations.put("More Fog Density Config", "更多雾密度配置");
        translations.put("Height Fog Config", "高度雾配置");
        translations.put("Far Vanilla Fog Config", "远原版雾配置");
        translations.put("Light Shaft Config", "光轴配置");
        translations.put("Depth of Field Config", "景深配置");
        translations.put("Lighting Color", "光照颜色");
        translations.put("More Exposure Config", "更多曝光配置");
        translations.put("Color Grading Config", "颜色分级配置");
        
        // 精确匹配优先
        for (Map.Entry<String, String> entry : translations.entrySet()) {
            if (text.equals(entry.getKey())) {
                return entry.getValue();
            }
        }
        
        // 部分匹配
        for (Map.Entry<String, String> entry : translations.entrySet()) {
            if (text.toLowerCase().contains(entry.getKey().toLowerCase())) {
                return text.replaceAll("(?i)" + java.util.regex.Pattern.quote(entry.getKey()), entry.getValue());
            }
        }
        
        return text;
    }

    private static void writeTranslatedFile(File zipFile, List<String> translatedLines) {
        Path tempFile = null;
        try {
            // 创建临时文件来存储翻译内容
            tempFile = Files.createTempFile("zh_CN", ".lang");
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                for (String line : translatedLines) {
                    writer.write(line);
                    writer.newLine();
                }
            }
            
            // 创建新的ZIP文件，包含翻译后的语言文件
            String originalName = zipFile.getName().replace(".zip", "");
            String newZipName = originalName + "_zh_CN.zip";
            Path newZipPath = zipFile.getParentFile().toPath().resolve(newZipName);
            
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(newZipPath));
                 ZipFile originalZip = new ZipFile(zipFile)) {
                
                // 复制所有原始文件，除了en_US.lang
                Enumeration<? extends ZipEntry> entries = originalZip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String name = entry.getName();
                    
                    // 跳过原始的en_US.lang文件
                    if (name.equals("shaders/lang/en_US.lang")) {
                        continue;
                    }
                    
                    // 复制其他文件
                    ZipEntry newEntry = new ZipEntry(name);
                    zos.putNextEntry(newEntry);
                    
                    try (InputStream is = originalZip.getInputStream(entry)) {
                        byte[] buffer = new byte[8192];
                        int len;
                        while ((len = is.read(buffer)) > 0) {
                            zos.write(buffer, 0, len);
                        }
                    }
                    zos.closeEntry();
                }
                
                // 添加翻译后的zh_CN.lang文件
                ZipEntry langEntry = new ZipEntry("shaders/lang/zh_CN.lang");
                zos.putNextEntry(langEntry);
                
                try (InputStream is = Files.newInputStream(tempFile)) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = is.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
            }
            
            System.out.println("[ShaderTranslator] 翻译后的光影包已创建: " + newZipPath.toAbsolutePath());
            
            // 同时保存到输出目录作为备份
            String outputDir = Config.getOutputDirectory();
            Path outputPath = Paths.get(outputDir);
            if (!Files.exists(outputPath)) {
                Files.createDirectories(outputPath);
            }
            
            String fileName = originalName + "_zh_CN.lang";
            Path outputFile = outputPath.resolve(fileName);
            Files.copy(tempFile, outputFile, StandardCopyOption.REPLACE_EXISTING);
            
            System.out.println("[ShaderTranslator] 翻译文件备份已保存: " + outputFile.toAbsolutePath());
            
        } catch (Exception e) {
            System.err.println("[ShaderTranslator] 保存翻译文件时出错: " + e.getMessage());
            e.printStackTrace();
        } finally {
            // 确保删除临时文件
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception e) {
                    System.err.println("[ShaderTranslator] 删除临时文件失败: " + e.getMessage());
                }
            }
        }
    }
}