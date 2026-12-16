import { WithChildrenProps } from './WithChildrenProps';

export const VerticallyCentered = ({ children }: WithChildrenProps) => (
  <div style={{ display: 'flex' }}>
    <div style={{ alignSelf: 'center' }}>{children}</div>
  </div>
);
