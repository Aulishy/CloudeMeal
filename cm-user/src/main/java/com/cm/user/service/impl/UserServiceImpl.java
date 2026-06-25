package com.cm.user.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.cm.constant.MessageConstant;
import com.cm.dto.UserLoginDTO;
import com.cm.entity.User;
import com.cm.exception.LoginFailedException;
import com.cm.user.mapper.UserMapper;
import com.cm.properties.WeChatProperties;
import com.cm.user.service.UserService;
import com.cm.utils.HttpClientUtil;
import com.cm.vo.UserLoginVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
@EnableConfigurationProperties(WeChatProperties.class)
public class UserServiceImpl implements UserService {
    public static final String WX_LOGIN_URL = "https://api.weixin.qq.com/sns/jscode2session";
    @Autowired
    private WeChatProperties weChatProperties;
    @Autowired
    private UserMapper userMapper;

    @Transactional
    public User wxLogin(UserLoginDTO userLoginDTO) {
        log.info("开始微信登录流程，code: {}", userLoginDTO.getCode());

        //调用微信接口获取openid
        String openid = getOpenid(userLoginDTO.getCode());
        log.info("获取到的openid: {}", openid);

        //判断openid是否为空
        if (openid == null) {
            log.error("openid为空，登录失败");
            throw new LoginFailedException(MessageConstant.LOGIN_FAILED);
        }


        //判断是否为新用户，即判断当前用户id在数据库中是否存在
        log.info("查询用户是否存在，openid: {}", openid);
        User user = userMapper.getByOpenId(openid);

        //如果是新用户，自动完成注册，即插入数据
        if (user == null) {
            log.info("新用户，开始创建用户记录");
            user = User.builder()
                    .openid(openid)
                    .createTime(LocalDateTime.now())
                    .build();

            log.info("准备插入用户数据: {}", user);
            userMapper.insert(user);
            log.info("用户插入成功，生成的ID: {}", user.getId());
        } else {
            log.info("用户已存在，用户ID: {}, openid: {}", user.getId(), openid);
        }

        log.info("返回用户信息: {}", user);
        return user;
    }



    private String getOpenid(String code) {
        //调用微信接口实现登录
        Map<String, String> map = new HashMap<>();
        map.put("appid", weChatProperties.getAppid());
        map.put("secret", weChatProperties.getSecret());
        map.put("js_code", code);
        map.put("grant_type", "authorization_code");
        log.info("正在调用微信接口，参数为：{}", map);
        String json = null;
        try {
            log.info("正在发送 HTTP GET 请求到微信服务器...");
            json = HttpClientUtil.doGet(WX_LOGIN_URL, map);
            log.info("HTTP 请求成功，响应结果：{}", json);

        } catch (Exception e) {
            log.error("❌ HTTP 请求异常！", e);
            log.error("异常类型：{}", e.getClass().getName());
            log.error("异常信息：{}", e.getMessage());
            e.printStackTrace();
            return null;
        }

        if (json == null || json.trim().isEmpty()) {
            log.error("❌ 微信服务器返回空响应或响应为空字符串");
            return null;
        }

        try {
            JSONObject jsonObject = JSONObject.parseObject(json);

            if (jsonObject.containsKey("errcode")) {
                String errcode = jsonObject.getString("errcode");
                String errmsg = jsonObject.getString("errmsg");
                log.error("❌ 微信接口返回错误！");
                log.error("错误码：{}", errcode);
                log.error("错误信息：{}", errmsg);
                return null;
            }

            String openid = jsonObject.getString("openid");
            String sessionKey = jsonObject.getString("session_key");

            if (openid == null) {
                log.error("❌ 解析 openid 失败，响应数据：{}", json);
                return null;
            }

            log.info("✅ 成功获取 openid: {}", openid);
            log.info("session_key: {}", sessionKey);
            return openid;

        } catch (Exception e) {
            log.error("❌ 解析微信响应 JSON 失败", e);
            log.error("原始响应：{}", json);
            e.printStackTrace();
            return null;
        }
    }

    public String getUserNameById(Long id){
        return userMapper.getUserName(id);
    }
}
