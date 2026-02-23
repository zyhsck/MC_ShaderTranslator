package com.example.shadertranslator;

import java.io.InputStream;
import java.util.Properties;

public class Config {
    private static final Properties properties = new Properties();
    
    static {
        try (InputStream is = Config.class.getResourceAsStream("/shader-translator.properties")) {
            if (is != null) {
                properties.load(is);
            }
        } catch (Exception e) {
            System.err.println("[ShaderTranslator] 无法加载配置文件，使用默认设置");
        }
    }
    
    public static String getApiUrl() {
        return properties.getProperty("api.url", "https://translate.googleapis.com/translate_a/single");
    }
    
    public static int getApiTimeout() {
        return Integer.parseInt(properties.getProperty("api.timeout", "5000"));
    }
    
    public static int getApiRetries() {
        return Integer.parseInt(properties.getProperty("api.retries", "3"));
    }
    
    public static String getScanDirectory() {
        return properties.getProperty("scan.directory", "shaderpacks");
    }
    
    public static boolean isScanEnabled() {
        return Boolean.parseBoolean(properties.getProperty("scan.enabled", "true"));
    }
    
    public static String getOutputDirectory() {
        return properties.getProperty("output.directory", "translated-shaders");
    }
    
    public static boolean isOutputBackup() {
        return Boolean.parseBoolean(properties.getProperty("output.backup", "true"));
    }
}