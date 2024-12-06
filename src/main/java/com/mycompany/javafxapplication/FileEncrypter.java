package com.mycompany.javafxapplication;

import javax.crypto.Cipher;
import java.io.*;
import java.sql.Array;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static java.lang.Math.ceil;

public class FileEncrypter {
    private final String filePathToEncrypt;
    private final String fileName;
    private final int chunkSize;
    private final long fileSize;
    private final static String key = "LettuceCheeseBaconTomato12.99";

    static byte[] EncryptBytes(byte[] _bytes) {
        byte[] encryptedBytes = new byte[_bytes.length];

        int keyIndex = 0;
        for (int b = 0; b < _bytes.length; b++) {
            encryptedBytes[b] = ((byte) (_bytes[b] ^ key.charAt(keyIndex)));
            keyIndex++;
            if (keyIndex == key.length()) keyIndex = 0;
        }

        return encryptedBytes;
    }



    public FileEncrypter(File _fileToEncrypt) throws IOException {
        filePathToEncrypt = _fileToEncrypt.getPath();
        fileName = _fileToEncrypt.getName();
        System.out.printf("%s %s\n", filePathToEncrypt, fileName);

        // Retrieve FileSize and split into 4 chunks
        fileSize = _fileToEncrypt.length();
        chunkSize = (int)ceil(fileSize / 4.0);

        // Get input stream to read file contents into chunks
        FileInputStream fis = new FileInputStream(_fileToEncrypt);

        for (int i = 0; i < 4; i++) {
            // Create File for fileChunk
            File fileChunk = new File("Encrypted/chunk" + (i+1) + ".en");
            fileChunk.createNewFile();

            // Encrypt Chunk
            byte[] encryptedBytes = EncryptBytes(fis.readNBytes(chunkSize));

            // Write Chunk
            FileOutputStream chunkWriter = new FileOutputStream(fileChunk);
            chunkWriter.write(encryptedBytes);
        }

    }

    public File decryptFile() throws IOException {
        ArrayList<byte[]> fileBytes = new ArrayList<>() {};

        // Retrieve all chunkBytes into fileBytes
        for (int i = 0; i < 4; i++) {
            // Read chunkBytes
            FileInputStream fis = new FileInputStream(new File("Encrypted/chunk" + (i+1) + ".en"));
            byte[] chunkBytes = fis.readAllBytes();

            // Decrypt bytes
            chunkBytes = EncryptBytes(chunkBytes);

            // Add decrypted bytes to fileBytes
            fileBytes.add(chunkBytes);
        }

        // Create new file for decrypted bytes
        File decryptedFile = new File("Encrypted/" + fileName);
        decryptedFile.createNewFile();

        // Write fileBytes into decrypted File
        FileOutputStream decrFileWriter = new FileOutputStream(decryptedFile);
        for (int i = 0; i < 4; i++) {
            decrFileWriter.write(fileBytes.get(i));
        }


        return decryptedFile;
    }




    public static void main(String[] args) throws IOException {
        FileEncrypter fe = new FileEncrypter(new File("Files/EncryptTestOriginal.pdf"));
        File result = fe.decryptFile();
    }
}
