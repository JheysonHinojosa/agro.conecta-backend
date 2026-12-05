package com.agroconecta.estudent;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SecurityProbeController {

    @RequestMapping(path = "/api/{*path}", method = {
            RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT,
            RequestMethod.PATCH, RequestMethod.DELETE
    })
    ResponseEntity<String> apiProbe() {
        return ResponseEntity.ok("probe");
    }

    @PostMapping("/api/auth/logout")
    ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}
