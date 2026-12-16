import { ReactNode } from 'react';
import { WithHover } from '../../Utility/WithHover';

type TitleProps = {
  help: ReactNode;
  children: ReactNode;
};

/**
 * The title to display at the top of the form
 *
 * @param props The component props
 * @param props.help A help message to display on hover
 * @param props.children The title text
 */
export const Title = ({ help, children }: TitleProps) => (
  <h4>
    <WithHover triggerStyle={{ marginRight: 5 }} style={{ top: 30, left: 30 }}>
      {help}
    </WithHover>
    {children}
  </h4>
);
