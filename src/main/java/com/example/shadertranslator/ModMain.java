package com.example.shadertranslator;

import net.fabricmc.api.ModInitializer;

public class ModMain implements ModInitializer {
    @Override
    public void onInitialize() {
        System.out.println("[ShaderTranslator] Loaded");
        MenuListener.register();
        
        // 在后台线程中执行翻译，避免阻塞游戏启动
        Thread translationThread = new Thread(() -> {
            try {
                Thread.sleep(3000); // 等待3秒确保游戏完全加载
                System.out.println("[ShaderTranslator] 开始自动翻译光影包");
                ShaderScanner.scan();
            } catch (InterruptedException e) {
                System.err.println("[ShaderTranslator] 翻译线程被中断");
            }
        });
        translationThread.setDaemon(true);
        translationThread.start();
    }
}