"""
任务 4：机器学习预测模块（predict/predictor.py）

核心思想：
    城市快递的实际通行时间受“时段（早晚高峰）+ 天气（雨雪雾）+ 是否周末”影响显著。
    本模块使用 scikit-learn 的随机森林回归器（RandomForestRegressor）根据环境特征预测
    一个“路网通行时间缩放系数 traffic_factor”（如 1.0 表示畅通，1.45 表示雨天早高峰拥堵），
    再将该系数注入下游 PathFinder 修正所有路段的实际通行耗时。
"""

import numpy as np
from sklearn.ensemble import RandomForestRegressor
from app.schemas import EnvFeaturesDTO

# 将离散天气类别编码为有序数值特征（恶劣程度递增）
WEATHER_ENCODING = {"SUNNY": 0, "FOGGY": 1, "RAINY": 2, "SNOWY": 3}


class DeliveryPredictor:
    """基于随机森林回归的配送路网拥堵/通行时间系数预测器"""

    def __init__(self):
        # 30 棵决策树集成，固定 random_state=42 保证实验与答辩结果可复现
        self.model = RandomForestRegressor(n_estimators=30, random_state=42)
        self._train_synthetic_model()

    def _train_synthetic_model(self) -> None:
        """
        生成 300 条带高斯噪声的历史配送环境样本并完成离线拟合。
        特征向量 X = [小时(0~23), 天气编码(0~3), 是否周末(0/1)]
        目标标签 y = 实际通行时间 / 基准通行时间（下限截断为 0.85）
        """
        rng = np.random.default_rng(42)
        X, y = [], []
        for _ in range(300):
            hour = int(rng.integers(0, 24))
            weather = int(rng.integers(0, 4))
            is_weekend = int(rng.integers(0, 2))

            # 基础通行系数为 1.0
            factor = 1.0
            # 工作日早晚高峰（7-9点、17-19点）明显拥堵，午高峰（11-13点）轻度拥堵
            if not is_weekend and (7 <= hour <= 9 or 17 <= hour <= 19):
                factor += 0.35
            elif 11 <= hour <= 13:
                factor += 0.15
            # 恶劣天气逐级拉长通行耗时
            factor += weather * 0.12
            # 叠加轻微随机波动模拟真实路况不确定性
            factor += float(rng.normal(0.0, 0.03))
            X.append([hour, weather, is_weekend])
            y.append(max(0.85, factor))

        self.model.fit(np.array(X), np.array(y))

    def predict_traffic_factor(self, env: EnvFeaturesDTO) -> float:
        """根据当前规划场景的环境特征，推理预测拥堵系数（保留 3 位小数）。"""
        weather_code = WEATHER_ENCODING.get(env.weather, 0)
        features = np.array([[env.hour_of_day, weather_code, int(env.is_weekend)]])
        pred = float(self.model.predict(features)[0])
        return round(max(0.85, pred), 3)


# 模块级单例：服务启动时只训练一次，后续每次规划请求直接毫秒级推理
predictor = DeliveryPredictor()
