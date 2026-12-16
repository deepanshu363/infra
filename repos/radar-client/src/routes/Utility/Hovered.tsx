import { CSSProperties, ReactNode, useState } from 'react';

type HoveredProps = {
  children: ReactNode;
  style?: CSSProperties;
  on?: string;
  off?: string;
  onClick?: () => void;
};

/**
 * Wrap a component in a custom style when hovered
 *
 * @param props The component props
 * @param props.children The children to wrap
 * @param props.on The style to apply when hovered
 * @param props.off The style to apply when not hovered
 * @param props.onClick The click event handler
 */
export const Hovered = ({ children, style = {}, on, off, onClick }: HoveredProps) => {
  const [hovered, setHovered] = useState(false);
  return (
    <div
      className={hovered ? on : off}
      onClick={onClick}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      style={{
        ...style,
        transition: 'all 150ms',
      }}
    >
      {children}
    </div>
  );
};
