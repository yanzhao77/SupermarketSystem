package cn.bdqn.sys.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class Lookup {
    private Lookup() {}
    static <T> T require(T row) {
        if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "记录不存在");
        return row;
    }
    static String strip(String value) { return value == null ? "" : value.strip(); }
}
