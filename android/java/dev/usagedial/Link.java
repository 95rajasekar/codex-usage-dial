package dev.usagedial;
import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.*;
import javax.net.ssl.*;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

final class Link {
    final byte[] address,pin;
    final String secret;
    Link(String s) {
        String[] a=s.trim().split(":",-1);
        if(a.length!=4 || !a[0].equals("UD1") || !a[2].matches("[A-Za-z0-9_-]{43}") || !a[3].matches("[A-Za-z0-9_-]{32}"))throw new IllegalArgumentException();
        String[] parts=a[1].split("[.]",-1);
        if(parts.length!=4)throw new IllegalArgumentException();
        address=new byte[4];
        for(int i=0;i<4;i++){
            if(!parts[i].matches("[0-9]{1,3}")||Integer.parseInt(parts[i])>255) throw new IllegalArgumentException();
            address[i]=(byte)Integer.parseInt(parts[i]);
        }
        int x=address[0]&255,y=address[1]&255;
        if(!(x==10||x==192&&y==168||x==172&&y>=16&&y<=31))throw new IllegalArgumentException();
        pin=Base64.getUrlDecoder().decode(a[2]);secret=a[3];
    }
    String request() throws Exception {
        SSLContext context=SSLContext.getInstance("TLS");
        // Only the exact leaf certificate paired by the user is accepted.
        X509TrustManager trust=new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] chain,String type)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] chain,String type)throws CertificateException{
                if(chain==null||chain.length==0)throw new CertificateException();
                chain[0].checkValidity();
                try{
                    if(!MessageDigest.isEqual(pin,MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())))throw new CertificateException("Pairing changed");
                }catch(NoSuchAlgorithmException e){throw new CertificateException(e);}
            }
        };
        context.init(null,new TrustManager[]{trust},null);
        try(SSLSocket s=(SSLSocket)context.getSocketFactory().createSocket()){
            s.connect(new InetSocketAddress(InetAddress.getByAddress(address),48761),4500);
            s.setSoTimeout(5500);s.startHandshake();s.setSoTimeout(21000);
            s.getOutputStream().write((secret+"\n").getBytes(StandardCharsets.US_ASCII));
            s.getOutputStream().flush();
            BufferedInputStream in=new BufferedInputStream(s.getInputStream());
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            for(int i=0;i<2048;i++){
                int c=in.read();if(c<0)throw new EOFException();
                if(c==10)return bytes.toString("UTF-8");bytes.write(c);
            }
            throw new IOException();
        }
    }
}
