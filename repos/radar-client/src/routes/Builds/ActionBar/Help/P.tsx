import { WithChildrenProps } from '../../../Utility/WithChildrenProps';

/**
 * This exists because you can't put a <DIV> inside a <P>.
 */
export const P = ({ children }: WithChildrenProps) => (
  <div style={{ marginBottom: 15 }}>{children}</div>
);
