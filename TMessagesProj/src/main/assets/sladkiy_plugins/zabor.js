var meta = {
  name: "ЗаБоРчИк",
  description: ".zb текст → ТеКсТ зАбОрЧиКоМ",
  author: "tapokCLD",
  version: "1.0"
};

function onCommand(cmd, args) {
  if (cmd != "zb") return null;
  var out = "", up = true;
  for (var i = 0; i < args.length; i++) {
    var c = args.charAt(i);
    if (c.toLowerCase() != c.toUpperCase()) {
      out += up ? c.toUpperCase() : c.toLowerCase();
      up = !up;
    } else {
      out += c;
    }
  }
  return out;
}
