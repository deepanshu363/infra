import { ActionCreatorWithoutPayload, ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { ajaxGetEpicFactory, ajaxPostEpicFactory } from '../redux/helpers/ajaxEpicFactory';
import { AnyEpic, Api } from '../redux/helpers/types';
import { describe, expect, it, MockedFunction, vi } from 'vitest';

vi.mock('../redux/helpers/ajaxEpicFactory', async original => {
  const actual = (await original()) as object;
  return {
    ...actual,
    ajaxGetEpicFactory: vi.fn(),
    ajaxPostEpicFactory: vi.fn(),
  };
});

/**
 * This is a test for the generation of the URL
 * as used in the epic. Can be a string, if the
 * epic accepts a string as a URL. Can be an object
 * whose keys list the URLs should be provides
 * given the corresponding values when the epic's
 * UrlProvider function is invoked
 */
type UrlTest<T> = string | Api | { payload: T; url: string }[];

/**
 * This is a test for the creation of the request payload.
 * The `payload` and `state` are fed into the mapping
 * function and the result is asserted against `mapped`
 * or `error` depending on whether the mapping is
 * successful or not respectively.
 */
type RequestMapTest<T, M> = (
  | { request?: T; state: any; mapped: M; error?: undefined }
  | { request: T; state?: any; mapped: M; error?: undefined }
  | { request?: T; state: any; mapped?: undefined; error: string }
  | { request: T; state?: any; mapped?: undefined; error: string }
)[];

/**
 * This is a test for the creation of the response payload.
 * The `request` and `response` are fed into the mapping
 * function and the result is asserted against `mapped`.
 */
type ResponseMapTest<T, F> = (
  | { request?: T; response: any; mapped: F }
  | { request: T; response?: any; mapped: F }
)[];

/**
 * Generic Ajax Epic tester. Does not test the underlying implementation,
 * but rather only whether the epic was created correctly.
 *
 * @param creator Which method was used to create the epic
 * @param method The HTTP request method
 * @param epic The epic to test
 * @param urlTest The url that should be produced
 * @param pending The pending action
 * @param fulfilled The fulfilled action
 * @param rejected The rejected action
 * @param cancel The cancel action
 * @param requestMapTest Optional tests for the creation of request payload
 * @param responseMapTest Optional tests for the creation of response payload
 */
const ajaxEpicTester = <T extends (...args: any[]) => any, P, F, R, M>(
  creator: T,
  method: 'GET' | 'POST',
  epic: { [key: string]: AnyEpic },
  urlTest: UrlTest<M>,
  pending: ActionCreatorWithPayload<P>,
  fulfilled: ActionCreatorWithPayload<F>,
  rejected: ActionCreatorWithPayload<R>,
  cancel?: ActionCreatorWithoutPayload,
  requestMapTest?: RequestMapTest<P, M>,
  responseMapTest?: ResponseMapTest<P, F>,
) => {
  const name = Object.keys(epic)[0];
  describe(`Ajax ${method} Epic ${name}`, () => {
    it('should receive correct data', () => {
      expect(creator).toHaveBeenCalledTimes(1);
      const args = (creator as MockedFunction<typeof creator>).mock.calls[0];
      if (Array.isArray(urlTest)) {
        // The UrlProvider to the epic is a function => call every provided test case
        urlTest.forEach(({ url, payload }) => expect(args[0](payload)).toBe(url));
      } else {
        // The UrlProvider to the epic is a string or Api => match it exactly
        expect(args[0]).toBe(urlTest);
      }
      expect(args[1]).toBe(pending);
      expect(args[2]).toBe(fulfilled);
      expect(args[3]).toBe(rejected);
      if (cancel) {
        expect(args[4]()).toEqual(cancel());
      }
      if (requestMapTest) {
        requestMapTest.forEach(test => {
          if (test.error) {
            expect(() => args[5](test.request, test.state)).toThrow(test.error);
          } else {
            expect(args[5](test.request, test.state)).toEqual(test.mapped);
          }
        });
      }
      if (responseMapTest) {
        responseMapTest.forEach(({ request, response, mapped }) =>
          expect(args[6](response, request)).toEqual(mapped),
        );
      }
    });
  });
};

/**
 * Ajax GET Epic tester. Does not test the underlying implementation,
 * but rather only whether the epic was created correctly.
 *
 * @param epic The epic to test
 * @param urlTest The url that should be produced
 * @param pending The pending action
 * @param fulfilled The fulfilled action
 * @param rejected The rejected action
 * @param cancel The cancel action
 * @param requestMapTest Optional tests for the creation of request payload
 * @param responseMapTest Optional tests for the creation of response payload
 */
export const ajaxGetEpicTester = <P, F, R, M>(
  epic: { [key: string]: AnyEpic },
  urlTest: UrlTest<M>,
  pending: ActionCreatorWithPayload<P>,
  fulfilled: ActionCreatorWithPayload<F>,
  rejected: ActionCreatorWithPayload<R>,
  cancel?: ActionCreatorWithoutPayload,
  requestMapTest?: RequestMapTest<P, M>,
  responseMapTest?: ResponseMapTest<P, F>,
) =>
  ajaxEpicTester(
    ajaxGetEpicFactory,
    'GET',
    epic,
    urlTest,
    pending,
    fulfilled,
    rejected,
    cancel,
    requestMapTest,
    responseMapTest,
  );

/**
 * Ajax POST Epic tester. Does not test the underlying implementation,
 * but rather only whether the epic was created correctly.
 *
 * @param epic The epic to test
 * @param urlTest The url that should be produced
 * @param pending The pending action
 * @param fulfilled The fulfilled action
 * @param rejected The rejected action
 * @param cancel The cancel action
 * @param requestMapTest Optional tests for the creation of request payload
 * @param responseMapTest Optional tests for the creation of response payload
 */
export const ajaxPostEpicTester = <P, F, R, M>(
  epic: { [key: string]: AnyEpic },
  urlTest: UrlTest<M>,
  pending: ActionCreatorWithPayload<P>,
  fulfilled: ActionCreatorWithPayload<F>,
  rejected: ActionCreatorWithPayload<R>,
  cancel?: ActionCreatorWithoutPayload,
  requestMapTest?: RequestMapTest<P, M>,
  responseMapTest?: ResponseMapTest<P, F>,
) =>
  ajaxEpicTester(
    ajaxPostEpicFactory,
    'POST',
    epic,
    urlTest,
    pending,
    fulfilled,
    rejected,
    cancel,
    requestMapTest,
    responseMapTest,
  );
