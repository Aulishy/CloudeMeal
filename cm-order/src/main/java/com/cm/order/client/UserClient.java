package com.cm.order.client;

import com.cm.entity.AddressBook;
import com.cm.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient("cm-user") // 指向用户微服务
public interface UserClient {

    // 远程调用获取地址簿信息
    @GetMapping("/user/addressBook/{id}")
    Result<AddressBook> getAddressBookById(@PathVariable("id") Long id);

    // 远程调用获取用户名 (需要在 cm-user 提供这个纯内部查询接口)
    @GetMapping("/user/user/name/{id}")
    Result<String> getUserNameById(@PathVariable("id") Long id);
}