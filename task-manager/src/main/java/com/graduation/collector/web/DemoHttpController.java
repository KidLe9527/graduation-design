package com.graduation.collector.web;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Profile("demo")
@RestController
@RequestMapping("/demo")
public class DemoHttpController {
    @GetMapping(value = "/orders", produces = "application/json")
    public String orders() {
        return """
                [
                  {"order_id":1001,"customer":"North, Ltd.","amount":38.50},
                  {"order_id":1002,"customer":"Retail \\"East\\"","amount":75.00},
                  {"order_id":1003,"customer":"South Market","amount":12.00}
                ]
                """;
    }

    @GetMapping(value = "/bad-json", produces = "application/json")
    public String badJson() {
        return "[{\"order_id\":1001,}]";
    }

    @GetMapping("/unavailable")
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public void unavailable() {}
}
