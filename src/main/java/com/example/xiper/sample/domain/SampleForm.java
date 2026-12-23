package com.example.xiper.sample.domain;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** 공통 폼 컴포넌트 견본용 폼: 요소 종류별로 하나씩. */
public class SampleForm {

    @NotBlank(message = "{valid.sample.name.required}")
    @Size(max = 20, message = "{valid.sample.name.size}")
    private String name;

    @NotBlank(message = "{valid.sample.email.required}")
    @Email(message = "{valid.sample.email.format}")
    @Size(max = 100)
    private String email;

    @NotNull(message = "{valid.sample.age.required}")
    @Min(value = 1, message = "{valid.sample.age.min}")
    @Max(value = 150, message = "{valid.sample.age.max}")
    private Integer age;

    @Past(message = "{valid.sample.birthDate.past}")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) // input type=date 의 yyyy-MM-dd
    private LocalDate birthDate;

    @NotBlank(message = "{valid.sample.region.required}")
    private String region;

    @NotBlank(message = "{valid.sample.gender.required}")
    private String gender;

    @NotEmpty(message = "{valid.sample.interests.required}")
    private List<String> interests = new ArrayList<>();

    private boolean newsletter;

    @AssertTrue(message = "{valid.sample.agree.required}")
    private boolean agree;

    @Size(max = 500, message = "{valid.sample.memo.size}")
    private String memo;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public List<String> getInterests() { return interests; }
    public void setInterests(List<String> interests) { this.interests = interests; }
    public boolean isNewsletter() { return newsletter; }
    public void setNewsletter(boolean newsletter) { this.newsletter = newsletter; }
    public boolean isAgree() { return agree; }
    public void setAgree(boolean agree) { this.agree = agree; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
}
