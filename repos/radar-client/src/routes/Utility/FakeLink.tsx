import { CSSProperties, MouseEventHandler, ReactNode, useState } from 'react';

type FakeLinkProps = {
  id?: string;
  children: ReactNode;
  onClick: MouseEventHandler;
  style?: CSSProperties;
};

/**
 * A div styled to look like a link.
 * Should only be used for non-routable targets.
 *
 * @param props The component props
 * @param props.id The id of the link element
 * @param props.children The text to display
 * @param props.onClick The click event handler
 * @param props.style Any style over-rides
 */
export const FakeLink = ({ id, children, onClick, style }: FakeLinkProps) => {
  const [hovered, setHovered] = useState(false);
  return (
    <div
      data-testid={id}
      id={id}
      className="text-link"
      style={{
        display: 'inline-block',
        cursor: 'pointer',
        textDecoration: hovered ? 'underline' : undefined,
        ...style,
      }}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onClick={onClick}
    >
      {children}
    </div>
  );
};
