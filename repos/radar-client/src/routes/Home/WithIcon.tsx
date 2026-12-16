import { IconType } from 'react-icons';
import { ReactNode } from 'react';

type WithIconProps = {
  children: ReactNode;
  Icon: IconType;
};

export const WithIcon = ({ children, Icon }: WithIconProps) => (
  <div>
    <Icon style={{ float: 'right', margin: 15 }} size={60} />
    {children}
  </div>
);
