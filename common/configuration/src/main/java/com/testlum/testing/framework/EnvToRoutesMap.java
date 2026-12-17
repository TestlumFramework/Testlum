package com.testlum.testing.framework;

import com.testlum.testing.model.global_config.Routes;

import java.util.HashMap;
import java.util.Map;

public class EnvToRoutesMap extends HashMap<String, Routes> {
    public EnvToRoutesMap(final Map<? extends String, ? extends Routes> m) {
        super(m);
    }
}
