package com.copycatsplus.copycats.utility.fabric;

import com.copycatsplus.copycats.utility.NetworkHelper;
import com.copycatsplus.copycats.utility.Platform;

public class PlatformImpl {

    private static final NetworkHelper NETWORK_HELPER = new NetworkHelperImpl();

    public static Platform getCurrent() {
        return Platform.FABRIC;
    }

    public static NetworkHelper getNetworkHelper() {
        return NETWORK_HELPER;
    }
}
