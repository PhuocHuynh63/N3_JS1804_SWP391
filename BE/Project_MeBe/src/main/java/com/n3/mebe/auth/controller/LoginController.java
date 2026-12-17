package com.n3.mebe.auth.controller;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.user.service.IUserService;

import com.n3.mebe.auth.security.JwtUtilHelper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/login")
@RequiredArgsConstructor
public class LoginController {

    private final ILoginService loginServiceImp;

    private final JwtUtilHelper jwtUtilHelper;
    private final StringRedisTemplate stringRedisTemplate;
    private final IUserService userService;

    @PostMapping()
    ResponseEntity<?> signin(@RequestParam String username,
                             @RequestParam String password) {
        ResponseData responseData = new ResponseData();

        if (loginServiceImp.checkLogin(username, password)) {
            String token = jwtUtilHelper.generateToken(username);

            // Tạo khóa Redis để lưu trữ token
            String tokenKey = "TOKEN:" + token;

            // Lưu OTP vào Redis với thời gian tồn tại (TTL) là 1 days
            stringRedisTemplate.opsForValue().set(tokenKey, token, 1, TimeUnit.DAYS);
            String role = loginServiceImp.getUserRole(username);
            responseData.setData(token);
            responseData.setRole(role);
        } else {
            responseData.setData("");
            responseData.setDescription("Tên đăng nhập và password không đúng!");
            responseData.setSuccess(false);
        }

        return new ResponseEntity<>(responseData, HttpStatus.OK);
    }

    // Endpoint kiểm tra sự tồn tại của TOKEN
    @GetMapping("/check-token")
    public ResponseEntity<Map<String, String>> checkToken(@RequestParam String token) {
        Map<String, String> response = new HashMap<>();
        String tokenKey = "TOKEN:" + token;
        try {
            Boolean hasKey = stringRedisTemplate.hasKey(tokenKey);
            if (Boolean.TRUE.equals(hasKey)) {
                response.put("status", "Token exists");
            } else {
                response.put("status", "Token does not exist");
            }
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("status", "Error checking token");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }
}