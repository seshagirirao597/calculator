const result = document.querySelector("#result");
const history = document.querySelector("#history");
const themeToggle = document.querySelector("#theme-toggle");

let expression = "";
let justCalculated = false;

const formatNumber = (value) =>
  new Intl.NumberFormat("en-US", {
    maximumFractionDigits: 12,
  }).format(value);

function updateDisplay() {
  result.textContent = expression || "0";
}

function calculate() {
  if (!expression) return;

  try {
    const safeExpression = expression.replace(/%/g, "/100");
    if (!/^[0-9+\-*/().\s]+$/.test(safeExpression)) throw new Error("Invalid");

    const value = Function(`"use strict"; return (${safeExpression})`)();
    if (!Number.isFinite(value)) throw new Error("Invalid");

    history.textContent = `${expression} =`;
    expression = String(Number(value.toFixed(12)));
    result.textContent = formatNumber(Number(expression));
    justCalculated = true;
  } catch {
    history.textContent = expression;
    result.textContent = "Error";
    expression = "";
  }
}

document.querySelector(".keys").addEventListener("click", (event) => {
  const button = event.target.closest("button");
  if (!button) return;

  if (button.dataset.action === "clear") {
    expression = "";
    history.textContent = "";
    justCalculated = false;
  } else if (button.dataset.action === "backspace") {
    expression = expression.slice(0, -1);
    justCalculated = false;
  } else if (button.dataset.action === "equals") {
    calculate();
    return;
  } else {
    const value = button.dataset.value;
    if (justCalculated && /[0-9.]/.test(value)) expression = "";
    if (justCalculated && /[+\-*/%]/.test(value)) justCalculated = false;
    expression += value;
  }

  updateDisplay();
});

document.addEventListener("keydown", (event) => {
  if (/^[0-9+\-*/.%]$/.test(event.key)) {
    event.preventDefault();
    document.querySelector(`[data-value="${event.key}"]`)?.click();
  } else if (event.key === "Enter" || event.key === "=") {
    event.preventDefault();
    calculate();
  } else if (event.key === "Backspace") {
    document.querySelector('[data-action="backspace"]').click();
  } else if (event.key === "Escape") {
    document.querySelector('[data-action="clear"]').click();
  }
});

themeToggle.addEventListener("click", () => {
  document.body.classList.toggle("light");
  themeToggle.querySelector("span").textContent = document.body.classList.contains("light") ? "☀" : "☾";
});
