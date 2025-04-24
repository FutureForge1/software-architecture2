package com.webshop.user.controller;

import com.google.code.kaptcha.impl.DefaultKaptcha;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

@RestController
@CrossOrigin  //跨域
public class CaptchaController {
    @Autowired
    private DefaultKaptcha defaultKaptcha;



    @Autowired
    private RedisTemplate<String, String> redisTemplateString;

    @GetMapping("/createImageCode")
    public void createImageCode(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store, no-cache");
        response.setContentType("image/jpeg");

        // 生成文字验证码
        String text = defaultKaptcha.createText();
        // 生成图片验证码
        BufferedImage image = defaultKaptcha.createImage(text);
        // 这里我们使用redis缓存验证码的值，并设置过期时间为60秒
        redisTemplateString.opsForValue().set("imageCode",text,60, TimeUnit.SECONDS);

        ServletOutputStream out = response.getOutputStream();
        ImageIO.write(image, "jpg", out);
        out.flush();
        out.close();
    }

    // 验证验证码

    /**
     * 这个验证的返回的值有问题的，不能返回一个true啊，至少用类似token或者加密的方法吧，我把这一部分的内容放到tokens中了
     * @param inputCaptcha
     * @return
     */
    @PostMapping("/api/captcha/validate")
    public ResponseEntity<Boolean> validateCaptcha(@RequestParam("inputCaptcha") String inputCaptcha) {
        // 从 Redis 获取验证码
        String cachedCaptcha = redisTemplateString.opsForValue().get("imageCode");

        System.out.println(cachedCaptcha);
        // 验证是否存在
        if (cachedCaptcha == null) {
            return ResponseEntity.ok(false); // 验证码已过期
        }

        // 验证验证码（忽略大小写）
        boolean isValid = cachedCaptcha.equalsIgnoreCase(inputCaptcha);

        // 若验证通过，则可选择删除验证码，防止重复使用
        if (isValid) {
            redisTemplateString.delete("imageCode");
        }

        return ResponseEntity.ok(isValid);
    }
}
