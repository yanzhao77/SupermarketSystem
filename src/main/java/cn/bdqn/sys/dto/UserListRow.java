package cn.bdqn.sys.dto;

public record UserListRow(Long id, String userCode, String userName, Integer gender,
                          String phone, Long userRole, String roleName) {}
