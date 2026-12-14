package cn.bdqn.sys.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.ui.Model;
import org.springframework.web.util.UriComponentsBuilder;

final class Pages {
    private Pages() {}

    static String listing(String section, IPage<?> page, Map<String, ?> filters, Model model,
                          HttpServletRequest request, HttpServletResponse response) {
        return listing(section, section, page, filters, model, request, response);
    }

    static String listing(String section, String route, IPage<?> page, Map<String, ?> filters, Model model,
                          HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Vary", "HX-Request, HX-History-Restore-Request");
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("page", page);
        model.addAttribute("previous", page.getCurrent() > 1
            ? url(request, route, Math.min(page.getCurrent() - 1, Math.max(1, page.getPages())), page.getSize(), filters) : null);
        model.addAttribute("next", page.getCurrent() < page.getPages()
            ? url(request, route, page.getCurrent() + 1, page.getSize(), filters) : null);
        boolean fragment = "true".equals(request.getHeader("HX-Request"))
            && !"true".equals(request.getHeader("HX-History-Restore-Request"));
        return fragment ? section + "/results :: results" : section + "/index";
    }

    private static String url(HttpServletRequest req, String section, long current, long size, Map<String, ?> filters) {
        var builder = UriComponentsBuilder.fromPath(req.getContextPath()).path("/" + section)
            .queryParam("current", current).queryParam("size", size);
        var variables = new java.util.HashMap<String, Object>();
        filters.forEach((key, value) -> {
            if (value != null) {
                builder.queryParam(key, "{" + key + "}");
                variables.put(key, value);
            }
        });
        return builder.encode().buildAndExpand(variables).toUriString();
    }
}
