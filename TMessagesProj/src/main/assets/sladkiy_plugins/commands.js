var meta = {
  name: "Сладкие команды",
  description: ".help .calc .rand .flip .time .len — пиши прямо в чате",
  author: "tapokCLD",
  version: "1.0"
};

function onCommand(cmd, args, chatId) {
  if (cmd == "help") {
    return "🍬 Команды SladkiyGram:\n" +
      ".calc 2+2*2 — калькулятор\n" +
      ".rand 1 100 — случайное число\n" +
      ".flip — орёл или решка\n" +
      ".time — сколько времени\n" +
      ".len текст — длина текста\n" +
      ".zb текст — ЗаБоРчИк\n" +
      ".tr текст — транслит";
  }
  if (cmd == "calc") {
    var expr = args.replace(/,/g, ".").replace(/×/g, "*").replace(/÷/g, "/");
    if (!/^[0-9+\-*/().%\s]+$/.test(expr) || !expr.trim()) return "🧮 Не понял пример";
    var r = Function("return (" + expr + ")")();
    if (typeof r != "number" || !isFinite(r)) return "🧮 " + args + " = ошибка";
    return "🧮 " + args + " = " + (Math.round(r * 1e10) / 1e10);
  }
  if (cmd == "rand") {
    var p = args.split(/\s+/).map(Number);
    var a = isNaN(p[0]) ? 1 : p[0], b = isNaN(p[1]) ? 100 : p[1];
    if (a > b) { var t = a; a = b; b = t; }
    return "🎲 " + (a + Math.floor(Math.random() * (b - a + 1)));
  }
  if (cmd == "flip") return Math.random() < 0.5 ? "🪙 Орёл" : "🪙 Решка";
  if (cmd == "time") {
    var d = new Date();
    function two(n) { return (n < 10 ? "0" : "") + n; }
    return "🕒 " + two(d.getHours()) + ":" + two(d.getMinutes());
  }
  if (cmd == "len") return "📏 " + args.length + " символов";
  return null;
}
