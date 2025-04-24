package com.webshop.jwt.filter;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.code.kaptcha.impl.DefaultKaptcha;
import com.webshop.common.utils.Response;
import com.webshop.jwt.exception.UsernameOrPasswordNullException;
import com.webshop.jwt.utils.ResultUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Objects;

import static com.webshop.common.enums.ResponseCodeEnum.CAPTCHA_ERROR;


public class JwtAuthenticationFilter extends AbstractAuthenticationProcessingFilter {


    private final DefaultKaptcha defaultKaptcha;

    private final RedisTemplate<String, String> redisTemplateString;



    /**
     * 指定用户登录的访问地址
     */
    public JwtAuthenticationFilter( DefaultKaptcha defaultKaptcha, RedisTemplate<String, String> redisTemplateString) {
        super(new AntPathRequestMatcher("/tokens", "POST"));
        this.defaultKaptcha = defaultKaptcha;
        this.redisTemplateString = redisTemplateString;
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request, HttpServletResponse response) throws AuthenticationException, IOException, ServletException {

        ObjectMapper mapper = new ObjectMapper();
        // 解析提交的 JSON 数据
        JsonNode jsonNode = mapper.readTree(request.getInputStream());
        JsonNode usernameNode = jsonNode.get("username");
        JsonNode passwordNode =  jsonNode.get("password");

        JsonNode captchaNode = jsonNode.get("captcha");

        // 判断用户名、密码是否为空
        if (Objects.isNull(usernameNode) || Objects.isNull(passwordNode)
                || StringUtils.isBlank(usernameNode.textValue()) || StringUtils.isBlank(passwordNode.textValue())) {
            throw new UsernameOrPasswordNullException("用户名或密码不能为空");
        }

        // 判断验证码是否为空
        if (Objects.isNull(captchaNode) || StringUtils.isBlank(captchaNode.textValue())) {
            ResultUtil.fail(response, Response.fail(CAPTCHA_ERROR));
            return null;
        }

        String cachedCaptcha = redisTemplateString.opsForValue().get("imageCode");

        // 验证是否存在
        if (cachedCaptcha == null) {
            ResultUtil.fail(response, Response.fail(CAPTCHA_ERROR));
            return null;
        }

        // 验证验证码（忽略大小写）
        boolean isValid = cachedCaptcha.equalsIgnoreCase(captchaNode.textValue());

        // 若验证通过，则可选择删除验证码，防止重复使用
        if (isValid) {
            redisTemplateString.delete("imageCode");
        }else{
            ResultUtil.fail(response, Response.fail(CAPTCHA_ERROR));
            return null;
        }

        String username = usernameNode.textValue();
        String password = passwordNode.textValue();


        // 将用户名、密码封装到 Token 中
        UsernamePasswordAuthenticationToken usernamePasswordAuthenticationToken
                = new UsernamePasswordAuthenticationToken(username, password);
        return getAuthenticationManager().authenticate(usernamePasswordAuthenticationToken);
    }
}
