const GAP = 12

/**
 * Where every artist sits in the band. Desktop is a collage: a big circle, then two small ones stacked,
 * and so on. Mobile is one row. The selected artist is a square, with room for the details on desktop.
 * Positions are plain numbers, so a change of selection just gives every bubble a new target to spring to.
 */
export function bandLayout(count, selected, height, mobile, detailsWidth) {
  const small = (height - GAP) / 2
  const boxes = []
  let x = 0
  let turn = 0 // 0: big, 1: top of a pair, 2: bottom of a pair
  let pairX = 0
  for (let i = 0; i < count; i++) {
    if (i === selected) {
      boxes[i] = { x, y: 0, size: height, radius: 0 }
      x += height + GAP
      if (!mobile) x += detailsWidth + GAP
    } else if (mobile || turn === 0) {
      boxes[i] = { x, y: 0, size: height, radius: height / 2 }
      x += height + GAP
      turn = 1
    } else if (turn === 1) {
      pairX = x
      boxes[i] = { x, y: 0, size: small, radius: small / 2 }
      x += small + GAP
      turn = 2
    } else {
      boxes[i] = { x: pairX, y: small + GAP, size: small, radius: small / 2 }
      turn = 0
    }
  }
  return { boxes, width: Math.max(0, x - GAP) }
}
