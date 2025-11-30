package com.audit.xmlcomparator.controller;

import com.audit.xmlcomparator.service.XMLComparisonService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/upload")
@RequiredArgsConstructor
public class UploadXMLController {

    private final XMLComparisonService xmlComparisonService;

    @PostMapping("/xml")
    public ResponseEntity<> uploadXML(@RequestParam("file1") MultipartFile file1,
                                    @RequestParam("file2") MultipartFile file2) {


    }
}
