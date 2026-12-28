package com.fivemeowtes.pcbuild.parts.application.service;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fivemeowtes.pcbuild.parts.application.usecase.PriceCommandUseCase;
import com.fivemeowtes.pcbuild.parts.domain.model.PriceBatch;
import com.fivemeowtes.pcbuild.parts.domain.repository.PriceRepository;

@Service
class PriceCommandService implements PriceCommandUseCase {

	private static final Logger log = LoggerFactory.getLogger(PriceCommandService.class);

	private final PriceRepository prices;

	PriceCommandService(PriceRepository prices) {
		this.prices = prices;
	}

	@Override
	@Transactional
	public int save(PriceBatch batch) {
		prices.saveRun(batch);
		int saved = 0;
		for (PriceBatch.Item item : batch.prices()) {
			Optional<Long> partId = prices.findPartId(item.pcode());
			if (partId.isEmpty() || !item.isValid()) {
				log.warn("가격을 넣지 않음: 상품번호 {}, {}원", item.pcode(), item.unitPrice());
				continue;
			}
			prices.savePrice(partId.get(), item);
			prices.saveOffers(partId.get(), item);
			saved++;
		}
		return saved;
	}

}
