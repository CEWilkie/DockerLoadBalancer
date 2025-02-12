package io.github.cewilkie.dockerloadbalancer.loadbalancer;

import java.io.*;
import java.io.File;
import java.util.ArrayList;

import static java.lang.Math.ceil;

public class FileEncrypter {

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

    /*
    Encrypts and chunks the file into 250KB chunks
    returns number of chunks created from a file
     */

    public static ArrayList<String> encryptFile(String _fileName, int _userID) throws IOException {
        // Local File Exists
        File encryptingFile = new File(_userID + "_" + _fileName);
        if (!encryptingFile.exists()) throw new IOException("No Such File " + encryptingFile.getName());

        String fileName = _fileName.split("\\.", 2)[0]; // remove extension
        long fileSize = encryptingFile.length();
        int chunkSize = 2000; // n bytes per chunk
        int chunks = 0; 

        ArrayList<String> fileChunks = new ArrayList<>();
        if (fileSize == 0) { // if for whatever reason the file being uploaded is 0 bytes
            fileChunks.add(_userID + "_" + fileName + 1 + ".en");
            File fileChunk = new File(fileChunks.get(0));
            fileChunk.createNewFile();
            return fileChunks;
        }

        // Get input stream to read file contents into chunks
        FileInputStream fis = new FileInputStream(encryptingFile);

        while (fileSize > 0L) {
            chunks++;
            // Create File for fileChunk, chunk index starts at 1
            // format: [userID]_[fileOriginalName][chunkNumber].en
            String chunkName = _userID + "_" + fileName + chunks + ".en";
            fileChunks.add(chunkName);
            File fileChunk = new File(chunkName);
            fileChunk.createNewFile();

            // Encrypt Chunk
            byte[] encryptedBytes = EncryptBytes(fis.readNBytes(chunkSize));

            // Write Chunk
            FileOutputStream chunkWriter = new FileOutputStream(fileChunk);
            chunkWriter.write(encryptedBytes);
            chunkWriter.flush();

            // next chunk?
            fileSize -= chunkSize;
        }

        return fileChunks;
    }

    public static String decryptFile(int _userID, String _fileName, String _extension, int _numChunks) {
        ArrayList<byte[]> fileBytes = new ArrayList<>() {};

        // Retrieve all chunkBytes into fileBytes
        // chunk indexing starts at 1
        for (int i = 1; i < _numChunks + 1; i++) {
            // Read chunkBytes of files [userID]_[fileOriginalName][chunkNumber].en
            String chunkName = _userID + "_" + _fileName + i + ".en";
            try (FileInputStream fis = new FileInputStream(chunkName)) {
                byte[] chunkBytes = fis.readAllBytes();

                // Decrypt bytes
                chunkBytes = EncryptBytes(chunkBytes);

                // Add decrypted bytes to fileBytes
                fileBytes.add(chunkBytes);
            } catch (IOException e) {
                return "";
            }
        }

        // Create new file for decrypted bytes
        String composedFileName = _userID + "_" + _fileName + _extension;
        File decryptedFile = new File(composedFileName);
        try {
            decryptedFile.createNewFile();

            // Write fileBytes into decrypted File
            FileOutputStream decrFileWriter = new FileOutputStream(decryptedFile);
            for (int i = 0; i < _numChunks; i++) {
                decrFileWriter.write(fileBytes.get(i));
            }
        } catch (IOException e) {
            return "";
        }

        return composedFileName;
    }
}
