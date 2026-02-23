package com.example.shadertranslator;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class Translator {

    private static final String API =
        "https://api.mymemory.translated.net/get?q=%s&langpair=en|zh-CN";

    public static List<String> translateBatch(List<String> list) throws Exception {

        List<String> result=new ArrayList<>();

        for(String text:list){

            String url=String.format(API,URLEncoder.encode(text,"UTF-8"));

            HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            BufferedReader br=new BufferedReader(
                new InputStreamReader(conn.getInputStream(),StandardCharsets.UTF_8));

            StringBuilder sb=new StringBuilder();
            String line;
            while((line=br.readLine())!=null) sb.append(line);

            String json=sb.toString();

            int i=json.indexOf("\"translatedText\":\"")+18;
            int j=json.indexOf("\"",i);

            result.add(json.substring(i,j));
        }

        return result;
    }
}
