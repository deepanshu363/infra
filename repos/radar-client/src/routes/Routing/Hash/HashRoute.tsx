import { ReactNode } from 'react';
import { SubtitleProps } from './Subtitle';

export type HashRouteProps = SubtitleProps & {
  title: string;
  children: ReactNode;
};

/**
 * A route to be displayed when matched by a `HashSwitch`.
 *
 * @param props The component props
 * @param props.title The title to display in the `HashTab` of this route
 * @param props.children The children elements to wrap
 * @param props.subtitle The component props
 * @param props.item The type of item we are displaying the count for,
 *                   if the subtitle redux selector returns a number
 */
export const HashRoute = ({ children }: HashRouteProps) => <>{children}</>;
