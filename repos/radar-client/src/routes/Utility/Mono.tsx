import { WithChildrenAndStyleProps } from './WithChildrenProps';

/**
 * Render the children using a monospaced font
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 * @param props.style The CSS styles to apply to the wrapper
 */
export const Mono = ({ children, style }: WithChildrenAndStyleProps) => (
  <span style={{ ...style, fontFamily: "Menlo, Monaco, Consolas, 'Courier New', monospace" }}>
    {children}
  </span>
);
