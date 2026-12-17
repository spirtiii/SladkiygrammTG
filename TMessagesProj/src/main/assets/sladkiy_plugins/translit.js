var meta = {
  name: "Транслит",
  description: ".tr привет → privet",
  author: "tapokCLD",
  version: "1.0"
};

var map = { "а":"a","б":"b","в":"v","г":"g","д":"d","е":"e","ё":"yo","ж":"zh","з":"z","и":"i","й":"y",
  "к":"k","л":"l","м":"m","н":"n","о":"o","п":"p","р":"r","с":"s","т":"t","у":"u","ф":"f","х":"h",
  "ц":"ts","ч":"ch","ш":"sh","щ":"sch","ъ":"","ы":"y","ь":"","э":"e","ю":"yu","я":"ya" };

function onCommand(cmd, args) {
  if (cmd != "tr") return null;
  var out = "";
  for (var i = 0; i < args.length; i++) {
    var c = args.charAt(i), low = c.toLowerCase(), t = map[low];
    if (t === undefined) { out += c; continue; }
    out += (c != low && t.length) ? t.charAt(0).toUpperCase() + t.substring(1) : t;
  }
  return out;
}
