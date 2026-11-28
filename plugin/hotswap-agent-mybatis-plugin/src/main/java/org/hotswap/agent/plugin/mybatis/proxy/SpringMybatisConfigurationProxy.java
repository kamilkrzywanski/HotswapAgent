package org.hotswap.agent.plugin.mybatis.proxy;

import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.defaults.DefaultSqlSessionFactory;
import org.hotswap.agent.annotation.TestOnly;
import org.hotswap.agent.plugin.mybatis.transformers.ConfigurationCaller;
import org.hotswap.agent.util.ReflectionHelper;

import java.util.HashMap;
import java.util.Map;

public class SpringMybatisConfigurationProxy {

    protected static Map<Object, SpringMybatisConfigurationProxy> proxiedConfigurations = new HashMap<>();

    public SpringMybatisConfigurationProxy(Object sqlSessionFactoryBean) {
        this.sqlSessionFactoryBean = sqlSessionFactoryBean;
    }

    public static SpringMybatisConfigurationProxy getWrapper(Object sqlSessionFactoryBean) {
        return proxiedConfigurations.computeIfAbsent(
                sqlSessionFactoryBean,
                SpringMybatisConfigurationProxy::new
        );
    }

    public static boolean runningBySpringMybatis() {
        return !proxiedConfigurations.isEmpty();
    }

    public static void refreshProxiedConfigurations() {
        for (SpringMybatisConfigurationProxy wrapper : proxiedConfigurations.values())
            try {
                ConfigurationCaller.setInReload(wrapper.configuration, true);
                wrapper.refreshProxiedConfiguration();
                SpringMapperFactoryBean.reload();
                ConfigurationCaller.setInReload(wrapper.configuration, false);
            } catch (Exception e) {
                e.printStackTrace();
            }
    }

    public void refreshProxiedConfiguration() {
        Object sqlSessionFactory = ReflectionHelper.get(this.sqlSessionFactoryBean, "sqlSessionFactory");
        Object newSqlSessionFactory = ReflectionHelper.invoke(this.sqlSessionFactoryBean, "buildSqlSessionFactory");
        this.configuration = (Configuration) ReflectionHelper.get(newSqlSessionFactory, "configuration");
        // Without a configuration set on the factory bean, a new one is built. The mapper beans use the factory
        // created at startup, give it the new configuration.
        if (sqlSessionFactory instanceof DefaultSqlSessionFactory
                && ((DefaultSqlSessionFactory) sqlSessionFactory).getConfiguration() != this.configuration) {
            ReflectionHelper.set(sqlSessionFactory, DefaultSqlSessionFactory.class, "configuration", this.configuration);
        }
    }

    private Object sqlSessionFactoryBean;
    public Configuration configuration;

    public Configuration proxy(Configuration origConfiguration) {
        configuration = origConfiguration;
        return configuration;
    }

    public static boolean isMybatisEntity(Class<?> clazz) {
        for (SpringMybatisConfigurationProxy configurationProxy : proxiedConfigurations.values()) {
            if (ConfigurationCaller.isMybatisObj(configurationProxy.configuration, clazz)) {
                return true;
            }
        }

        return false;
    }

    @TestOnly
    protected static void reset() {
        proxiedConfigurations.clear();
    }
}
