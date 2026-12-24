package com.ecommerce.config;

import com.ecommerce.dao.ProductDao;
import com.ecommerce.dao.UserDao;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OperatorBootstrap implements CommandLineRunner {
    private final org.springframework.jdbc.core.JdbcTemplate db;
    private final UserDao users;
    private final ProductDao products;
    private final PasswordEncoder encoder;
    private final String password;

    public OperatorBootstrap(org.springframework.jdbc.core.JdbcTemplate db, UserDao users, ProductDao products, PasswordEncoder encoder,
                             @Value("${ECOMMERCE_OPERATOR_PASSWORD:123456}") String password) {
        this.db=db;
        this.users = users;
        this.products = products;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        var operator = users.find(UserDao.OPERATOR_USERNAME);
        if (operator == null) {
            if (password.length() < 6 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("商城运营者初始密码须至少 6 个字符且最多 72 字节");
            }
            users.insertOperator(encoder.encode(password));
            operator = users.find(UserDao.OPERATOR_USERNAME);
        }
        if (!operator.user().role().equals("MERCHANT")) {
            throw new IllegalStateException("商城运营者用户名 ecommerce 已被消费者账号占用");
        }
        users.ensureMerchant(operator.user().id());
        db.update("INSERT INTO website_administrators(user_id) VALUES (?) ON CONFLICT DO NOTHING",operator.user().id());
        products.assignSystemCatalog(operator.user().id());
    }
}
