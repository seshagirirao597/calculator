const form = document.querySelector("#search-form");
const cityInput = document.querySelector("#city");
const message = document.querySelector("#message");
const weather = document.querySelector("#weather");

const conditionMap = [
  [0, "Clear sky", "☀"],
  [1, "Mostly clear", "🌤"],
  [2, "Partly cloudy", "⛅"],
  [3, "Overcast", "☁"],
  [45, "Foggy", "🌫"],
  [48, "Depositing rime fog", "🌫"],
  [51, "Light drizzle", "🌦"],
  [53, "Drizzle", "🌦"],
  [55, "Heavy drizzle", "🌧"],
  [61, "Light rain", "🌧"],
  [63, "Rain", "🌧"],
  [65, "Heavy rain", "🌧"],
  [71, "Light snow", "🌨"],
  [73, "Snow", "❄"],
  [75, "Heavy snow", "❄"],
  [80, "Rain showers", "🌦"],
  [81, "Rain showers", "🌦"],
  [82, "Heavy showers", "🌧"],
  [95, "Thunderstorm", "⛈"],
];

function condition(code) {
  return conditionMap.find(([value]) => value === Number(code)) || [code, "Weather", "🌤"];
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const city = cityInput.value.trim();
  if (!city) {
    message.textContent = "Please enter a city name.";
    cityInput.focus();
    return;
  }

  const button = form.querySelector("button");
  button.disabled = true;
  message.textContent = "Finding the forecast…";

  try {
    const response = await fetch(`/api/weather?q=${encodeURIComponent(city)}`);
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || "Unable to load weather.");

    const current = condition(data.weatherCode);
    document.querySelector("#location").textContent =
      [data.location, data.region, data.country].filter(Boolean).filter((value, i, all) => all.indexOf(value) === i).join(", ");
    document.querySelector("#condition").textContent = current[1];
    document.querySelector("#weather-icon").textContent = current[2];
    document.querySelector("#temperature").textContent = `${Math.round(data.temperature)}°`;
    document.querySelector("#feels").textContent = `Feels like ${Math.round(data.feelsLike)}°`;
    document.querySelector("#humidity").textContent = `${data.humidity}%`;
    document.querySelector("#wind").textContent = `${Math.round(data.windSpeed)} km/h`;
    document.querySelector("#rain").textContent = `${data.precipitation} mm`;

    document.querySelector("#forecast").innerHTML = data.daily.map((day) => {
      const dayCondition = condition(day.code);
      const date = new Date(`${day.date}T12:00:00`);
      const label = date.toLocaleDateString(undefined, { weekday: "short" });
      return `<article class="forecast-day">
        <strong>${label}</strong>
        <span class="icon">${dayCondition[2]}</span>
        <span class="temps">${Math.round(day.max)}° / ${Math.round(day.min)}°</span>
        <span class="rain">${day.rain}% rain</span>
      </article>`;
    }).join("");

    const firstDate = data.daily[0]?.date;
    const lastDate = data.daily[data.daily.length - 1]?.date;
    document.querySelector("#forecast-range").textContent =
      firstDate && lastDate ? `${firstDate.slice(5)} — ${lastDate.slice(5)}` : "";

    weather.hidden = false;
    message.textContent = "";
  } catch (error) {
    message.textContent = error.message;
  } finally {
    button.disabled = false;
  }
});
