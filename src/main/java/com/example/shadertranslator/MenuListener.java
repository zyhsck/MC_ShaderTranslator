package com.example.shadertranslator;

public class MenuListener {

    public static void register(){
        System.out.println("[ShaderTranslator] MenuListener registered");
        new Thread(ShaderScanner::scan).start();
    }
}
