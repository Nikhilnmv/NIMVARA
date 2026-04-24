package com.nimvara.auth.dto;

import com.nimvara.user.model.Jurisdiction;
import lombok.Data;

@Data
public class SignupRequest {
    private String name;
    private String email;
    private String password;
    private Integer age;
    private Jurisdiction jurisdiction;
}
