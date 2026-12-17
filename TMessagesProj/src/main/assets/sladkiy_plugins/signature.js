var meta = {
  name: "Сладкая подпись",
  description: "Добавляет 🍬 в конец каждого сообщения",
  author: "tapokCLD",
  version: "1.0"
};

function onSend(text, chatId) {
  if (text.charAt(0) == ".") return null;
  return text + " 🍬";
}
