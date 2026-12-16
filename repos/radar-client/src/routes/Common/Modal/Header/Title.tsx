import { WithChildrenProps } from '../../../Utility/WithChildrenProps';

export const Title = ({ children }: WithChildrenProps) => (
  <h4 style={{ margin: '5px 0', fontSize: 20, fontWeight: 800 }}>{children}</h4>
);
