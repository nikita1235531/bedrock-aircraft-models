package flightblocks;

import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.swing.*;

/** Explicit Java 21 client setup. Never called by NeoForge or by a server. */
public final class TerrainSetup {
    private record FileSpec(String name,long size,String hash,URI url){
        boolean valid(Path path) throws Exception {
            if(!Files.isRegularFile(path)||Files.size(path)!=size)return false;
            var digest=MessageDigest.getInstance("SHA-512");
            try(var in=new DigestInputStream(Files.newInputStream(path),digest)){
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest()).equals(hash);
        }
        void fetch(Path file) throws Exception {
            if(!"https".equals(url.getScheme())||!"cdn.modrinth.com".equals(url.getHost()))
                throw new IOException("Unexpected source");
            var connection=url.toURL().openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(60000);
            connection.setRequestProperty("User-Agent","FlightBlocks/0.9.40 client installer");
            try(var in=connection.getInputStream()){
                Files.copy(in,file);
            }
            if(!valid(file))throw new IOException("SHA-512: "+name);
        }
    }
    static void install(Path mods) throws Exception {
        if(!Files.isDirectory(mods)||!"mods".equalsIgnoreCase(mods.getFileName().toString()))
            throw new IOException("Выберите папку mods клиентской сборки.");
        var needed=new ArrayList<FileSpec>();
        try(var in=new BufferedReader(new InputStreamReader(TerrainSetup.class.getResourceAsStream("/terrain.lock")))){
            for(String line:in.lines().toList()){
                String[] r=line.split(" ");
                var file=new FileSpec(r[0],Long.parseLong(r[1]),r[2],URI.create(r[3]));
                String prefix=file.name.split("-[0-9]")[0].toLowerCase(Locale.ROOT);
                if(prefix.startsWith("sodium"))prefix="sodium";
                if(prefix.startsWith("geckolib"))prefix="geckolib";
                boolean found=false;
                try(var entries=Files.list(mods)){
                    for(Path path:entries.toList()){
                        String n=path.getFileName().toString().toLowerCase(Locale.ROOT);
                        if(!n.endsWith(".jar")||!n.startsWith(prefix+"-"))continue;
                        if(prefix.equals("sodium")&&!n.matches("sodium-(neoforge-|fabric-)?[0-9].*"))continue;
                        if(found||!file.valid(path))throw new IOException("Проверьте версию или дубликат: "+path);
                        found=true;
                    }
                }
                if(!found)needed.add(file);
            }
        }
        if(needed.isEmpty())return;
        Path stage=Files.createTempDirectory(mods,".flightblocks-");
        try{
            for(var item:needed){
                System.out.println(item.name);
                item.fetch(stage.resolve(item.name));
            }
            for(var item:needed)Files.move(stage.resolve(item.name),mods.resolve(item.name));
        }finally{
            for(var item:needed)Files.deleteIfExists(stage.resolve(item.name));
            Files.deleteIfExists(stage);
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length==1){install(Path.of(args[0]).toAbsolutePath());return;}
        var chooser=new JFileChooser(new File(TerrainSetup.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParentFile());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Flight Blocks • Выберите клиентскую папку mods");
        if(chooser.showOpenDialog(null)!=JFileChooser.APPROVE_OPTION)return;
        var folder=chooser.getSelectedFile().toPath();
        if(JOptionPane.showConfirmDialog(null,"Установить Voxy, Roxy, Sodium, Forgified Fabric API и GeckoLib с Modrinth в "+folder+"?",
                "NeoForge 1.21.1",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{
            install(folder);
            JOptionPane.showMessageDialog(null,"Готово. Убедитесь, что Flight Blocks установлен в выбранной папке mods.");
        }catch(Exception e){JOptionPane.showMessageDialog(null,e.toString(),"Flight Blocks",JOptionPane.ERROR_MESSAGE);}
    }
}
