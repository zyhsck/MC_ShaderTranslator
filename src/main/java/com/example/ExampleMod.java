package com.example;

import net.fabricmc.api.ModInitializer;
import com.example.shadertranslator.ShaderScanner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExampleMod implements ModInitializer {
	public static final String MOD_ID = "modid";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		LOGGER.info("Shader Translator Mod 正在启动...");
		
		// 启动异步扫描任务，避免阻塞游戏启动
		new Thread(() -> {
			try {
				Thread.sleep(3000); // 等待3秒确保游戏完全启动
				LOGGER.info("开始扫描shaderpacks目录中的光影包...");
				ShaderScanner.scan();
				LOGGER.info("扫描任务完成！");
			} catch (Exception e) {
				LOGGER.error("扫描过程中发生错误", e);
			}
		}, "ShaderTranslator-Scanner").start();
		
		LOGGER.info("Shader Translator Mod 启动完成！");
	}
}