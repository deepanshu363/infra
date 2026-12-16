import { WithChildrenProps } from '../../../../Utility/WithChildrenProps';

/**
 * Highlights a word.
 * Used to highlight dynamically configured parameters.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const Highlighted = ({ children }: WithChildrenProps) => (
  <span className="text-success" style={{ textDecoration: 'underline' }}>
    {children}
  </span>
);
