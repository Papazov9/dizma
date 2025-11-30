package com.audit.xmlcomparator.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class XMLComparisonService {
    public String compareXMLFiles(MultipartFile xml1, MultipartFile xml2) {
        // Implement XML comparison logic here
        return "Comparison result";
    }
}
