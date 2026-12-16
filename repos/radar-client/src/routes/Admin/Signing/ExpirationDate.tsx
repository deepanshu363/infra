import { parse, isPast, isValid } from 'date-fns';

type ExpirationDateProps = {
  date: string;
};

/**
 * Checks whether a signing certificate expiration date is valid and in the future.
 *
 * @param date The certificate expiration date as a string
 * @returns A boolean value indicating whther the date is valid
 */
export const isExpirationDateValid = (date: string) => {
  var parsed = parse(date, 'yyyy-MM-dd', new Date());
  return isValid(parsed) && !isPast(parsed);
};

/**
 * Checks whether a signing certificate expiration date is valid and in the future.
 * Highlights invalid or expired values in red.
 *
 * @param props The component props
 * @param props.date The certificate expiration date as a string
 */
export const ExpirationDate = ({ date }: ExpirationDateProps) => {
  if (!isExpirationDateValid(date)) {
    return <span className="text-danger">{date}</span>;
  }
  return <>{date}</>;
};
