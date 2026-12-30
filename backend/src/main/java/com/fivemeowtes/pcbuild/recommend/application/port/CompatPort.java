package com.fivemeowtes.pcbuild.recommend.application.port;

import java.util.List;

import com.fivemeowtes.pcbuild.recommend.domain.model.Compatibility;
import com.fivemeowtes.pcbuild.recommend.domain.model.Item;
import com.fivemeowtes.pcbuild.recommend.domain.model.OwnedItem;
import com.fivemeowtes.pcbuild.recommend.domain.model.Purpose;
import com.fivemeowtes.pcbuild.recommend.domain.model.UpgradeCheck;

/** 추천이 간섭 확인에 묻는 것 */
public interface CompatPort {

	/** 견적 하나를 만들 때 수천 번 물어서, 부품을 미리 넘겨 준비한다. */
	Compatibility prepare(Purpose purpose, List<Item> shop);

	/** 쓰던 부품이 섞인 견적용. 쓰던 부품끼리는 이미 같이 쓰고 있어 보지 않는다. */
	UpgradeCheck prepareUpgrade(List<Item> shop, List<OwnedItem> owned);

}
