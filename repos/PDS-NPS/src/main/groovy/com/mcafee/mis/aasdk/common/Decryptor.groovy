package com.mcafee.mis.aasdk.common

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class Decryptor {
    static String decrypt(String masterKey, String encryptedValue) {
        String decryptedString = null
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            byte[] keyBytes = new byte[16]
            byte[] b = masterKey.getBytes("UTF-8")
            int len = b.length
            if(len > keyBytes.length) {
                len = keyBytes.length
            }
            System.arraycopy(b, 0, keyBytes, 0, len)
            SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES")
            IvParameterSpec ivSpec = new IvParameterSpec(keyBytes)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
            byte[] results = cipher.doFinal(Base64.getDecoder().decode(encryptedValue))
            decryptedString = new String(results, "UTF-8")
        } catch (Exception ignore) {

        }
        return decryptedString
    }

    static String encrypt(String masterKey, String valueToEncrypt) {
        String encryptedString = null
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            byte[] keyBytes = new byte[16]
            byte[] b = masterKey.getBytes("UTF-8")
            int len = b.length
            if(len > keyBytes.length) {
                len = keyBytes.length
            }
            System.arraycopy(b, 0, keyBytes, 0, len)
            SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES")
            IvParameterSpec ivSpec = new IvParameterSpec(keyBytes)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
            byte[] encrypted = cipher.doFinal(valueToEncrypt.getBytes("UTF-8"))
            byte[] results = Base64.getEncoder().encode(encrypted)
            //byte[] results = cipher.doFinal(Base64.getEncoder().encode(valueToEncrypt))
            encryptedString = new String(results, "UTF-8")
        } catch (Exception ignore) {

        }
        return encryptedString
    }
}
