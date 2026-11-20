package cn.edu.qhucraft.web;

import cn.edu.qhucraft.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/csrf")
public class CsrfController {

    @GetMapping
    public ApiResponse<Map<String, String>> csrf(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token == null) {
            token = (CsrfToken) request.getAttribute("_csrf");
        }
        Map<String, String> data = new LinkedHashMap<>();
        if (token != null) {
            data.put("token", token.getToken());
            data.put("headerName", token.getHeaderName());
            data.put("parameterName", token.getParameterName());
        }
        return ApiResponse.ok(data);
    }
}
