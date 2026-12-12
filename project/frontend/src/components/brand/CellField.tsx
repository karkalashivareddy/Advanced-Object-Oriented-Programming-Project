import type { CSSProperties } from 'react';
import { cx } from '@/lib/utils';

interface CellFieldProps {
  className?: string;
  dense?: boolean;
}

const CELLS = [
  { x: 8, y: 76, size: 26 },
  { x: 21, y: 44, size: 17 },
  { x: 34, y: 68, size: 31 },
  { x: 47, y: 34, size: 20 },
  { x: 59, y: 72, size: 24 },
  { x: 71, y: 42, size: 15 },
  { x: 83, y: 66, size: 28 },
  { x: 93, y: 31, size: 18 },
];

/** Static decorative red-cell artwork. */
export function CellField({ className, dense = false }: CellFieldProps) {
  return (
    <div className={cx('cell-field', dense && 'cell-field--dense', className)} aria-hidden="true">
      {CELLS.map((cell) => (
        <span
          key={cell.x}
          className="cell-field__cell"
          style={
            {
              '--cell-x': `${cell.x}%`,
              '--cell-y': `${cell.y}%`,
              '--cell-size': `${cell.size}px`,
            } as CSSProperties
          }
        />
      ))}
    </div>
  );
}
