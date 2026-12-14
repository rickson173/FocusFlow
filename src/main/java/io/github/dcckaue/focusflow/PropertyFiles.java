package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Properties;

/** Preserves the existing UTF-8 properties codecs and backup format. */
final class PropertyFiles {
    private PropertyFiles(){}
    static Properties load(Path file)throws IOException {
        byte[] bytes=LocalData.read(file);if(bytes==null)return null;
        Properties p=new Properties();
        try(var reader=new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8)){p.load(reader);}
        catch(IllegalArgumentException e){throw new IOException("Arquivo inválido: "+file.getFileName(),e);}
        return p;
    }
    static void save(Path file,Properties p,String comment)throws IOException {
        save(file,p,comment,false);
    }
    static void save(Path file,Properties p,String comment,boolean finishFocus)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(var writer=new OutputStreamWriter(out,StandardCharsets.UTF_8)){p.store(writer,comment);}
        LocalData.write(file,out.toByteArray(),finishFocus);
    }
}
