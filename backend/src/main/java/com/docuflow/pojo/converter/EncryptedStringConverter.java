package com.docuflow.pojo.converter;

import com.docuflow.security.AesGcmEncryptor;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Converter
@Component
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private static volatile AesGcmEncryptor encryptor;

    public EncryptedStringConverter() {
    }

    @Autowired
    public EncryptedStringConverter(AesGcmEncryptor encryptor) {
        EncryptedStringConverter.encryptor = encryptor;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || encryptor == null) {
            return attribute;
        }
        return encryptor.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || encryptor == null) {
            return dbData;
        }
        return encryptor.decrypt(dbData);
    }
}
