import numpy as np
from sklearn.ensemble import RandomForestRegressor
from app.schemas import EnvFeaturesDTO

WEATHER_ENCODING = {"SUNNY": 0, "FOGGY": 1, "RAINY": 2, "SNOWY": 3}


class DeliveryPredictor:
    """任务4：机器学习预测 —— 基于随机森林预测路网拥堵/通行时间系数"""

    def __init__(self):
        self.model = RandomForestRegressor(n_estimators=30, random_state=42)
        self._train_synthetic_model()

    def _train_synthetic_model(self) -> None:
        rng = np.random.default_rng(42)
        X, y = [], []
        for _ in range(300):
            hour = int(rng.integers(0, 24))
            weather = int(rng.integers(0, 4))
            is_weekend = int(rng.integers(0, 2))

            factor = 1.0
            if not is_weekend and (7 <= hour <= 9 or 17 <= hour <= 19):
                factor += 0.35
            elif 11 <= hour <= 13:
                factor += 0.15
            factor += weather * 0.12
            factor += float(rng.normal(0.0, 0.03))
            X.append([hour, weather, is_weekend])
            y.append(max(0.85, factor))

        self.model.fit(np.array(X), np.array(y))

    def predict_traffic_factor(self, env: EnvFeaturesDTO) -> float:
        weather_code = WEATHER_ENCODING.get(env.weather, 0)
        features = np.array([[env.hour_of_day, weather_code, int(env.is_weekend)]])
        pred = float(self.model.predict(features)[0])
        return round(max(0.85, pred), 3)


predictor = DeliveryPredictor()
