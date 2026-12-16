import { WithChildrenProps } from '../Utility/WithChildrenProps';

export const Title = ({ children }: WithChildrenProps) => (
  <h3 style={{ margin: '20px 20px 0 20px' }}>{children}</h3>
);
