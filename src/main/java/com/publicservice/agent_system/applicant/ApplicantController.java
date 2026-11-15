package com.publicservice.agent_system.applicant;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/applicants")
@RequiredArgsConstructor
public class ApplicantController {

    private final ApplicantService applicantService;

    @GetMapping                       // GET /api/applicants?name=홍
    public List<ApplicantResponse> search(@RequestParam(required = false) String name) {
        return applicantService.search(name);
    }
}
