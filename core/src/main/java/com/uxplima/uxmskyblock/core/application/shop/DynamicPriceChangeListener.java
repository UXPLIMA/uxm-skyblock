package com.uxplima.uxmskyblock.core.application.shop;

import com.uxplima.uxmskyblock.core.domain.shop.PriceUpdateEvent;

@FunctionalInterface
public interface DynamicPriceChangeListener {

    void onPriceChanged(PriceUpdateEvent event);
}
