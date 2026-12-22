// Список масок. Порядок — это номер в настройках: новые только в конец.
// fur — длина меха на лице в сантиметрах, warp — искажения (точки лица, радиус и сила), mouth — что летит изо рта, pair — у каждого своя.
const EYE_L = [33, 133];
const EYE_R = [362, 263];
const MOUTH = [13, 14, 61, 291];
module.exports = [
  { id: 'none', name: 'Без маски' },
  { id: 'crown', name: 'Корона', skin: 'crown', mouth: 'spark' },
  { id: 'glasses', name: 'Очки', skin: 'glasses' },
  { id: 'hearts', name: 'Сердечки', skin: 'hearts', mouth: 'heart' },
  { id: 'clown', name: 'Клоун', skin: 'clown', mouth: 'confetti', partFur: 1.0 },
  { id: 'flowers', name: 'Венок', skin: 'flowers' },
  { id: 'candy', name: 'Конфетки', skin: 'candy', mouth: 'candy' },
  { id: 'cat', name: 'Котик', skin: 'cat', fur: 0.85, warp: [[EYE_L, 2.9, 0.16], [EYE_R, 2.9, 0.16]] },
  { id: 'bunny', name: 'Зайка', skin: 'bunny', fur: 0.75, warp: [[EYE_L, 2.9, 0.2], [EYE_R, 2.9, 0.2]] },
  { id: 'stars', name: 'Звёзды', skin: 'stars', mouth: 'star' },
  { id: 'dog', name: 'Пёсик', skin: 'dog', fur: 0.85, warp: [[EYE_L, 2.9, 0.18], [EYE_R, 2.9, 0.18]] },
  { id: 'fox', name: 'Лиса', skin: 'fox', fur: 0.95 },
  { id: 'tiger', name: 'Тигр', skin: 'tiger', fur: 0.8 },
  { id: 'panda', name: 'Панда', skin: 'panda', fur: 0.8, warp: [[EYE_L, 2.8, 0.15], [EYE_R, 2.8, 0.15]] },
  { id: 'unicorn', name: 'Единорог', skin: 'unicorn', fur: 0.6, warp: [[EYE_L, 2.9, 0.18], [EYE_R, 2.9, 0.18]] },
  { id: 'demon', name: 'Демон', skin: 'demon', mouth: 'fire' },
  { id: 'angel', name: 'Ангел', skin: 'angel', mouth: 'spark' },
  { id: 'skull', name: 'Сладкий череп', skin: 'skull' },
  { id: 'robot', name: 'Робот', skin: 'robot', metal: true, mouth: 'spark' },
  { id: 'alien', name: 'Пришелец', skin: 'alien', mouth: 'bubble', warp: [[EYE_L, 4.0, 0.42], [EYE_R, 4.0, 0.42], [[152], 6.5, -0.3]] },
  { id: 'santa', name: 'Дед Мороз', skin: 'santa', mouth: 'snow' },
  { id: 'deer', name: 'Олень', skin: 'deer', fur: 0.75, mouth: 'snow' },
  { id: 'cats_dogs', name: 'Котик + пёсик', pair: ['cat', 'dog'] },
  { id: 'heaven_hell', name: 'Ангел + демон', pair: ['angel', 'demon'] },
  { id: 'eyes', name: 'Большие глаза', warp: [[EYE_L, 4.2, 0.55], [EYE_R, 4.2, 0.55], [MOUTH, 4.0, -0.35]] },
  { id: 'smile', name: 'Большой рот', warp: [[MOUTH, 6.6, 0.6], [EYE_L, 3.4, -0.35], [EYE_R, 3.4, -0.35]] },
];
