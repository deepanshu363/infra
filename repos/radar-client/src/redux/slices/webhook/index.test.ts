import { describe, expect, it } from 'vitest';
import {
  SET_BRANCH,
  ADD_PARAMETER,
  UPDATE_PARAMETER,
  REPLACE_PARAMETER,
  REMOVE_PARAMETER,
  RESET,
  initialState,
} from '.';
import reducer from '.';
import { dummyParameter, otherParameter } from '../jobs/index.test';
import { SHOW_WEBHOOK_URL_MODAL } from '../modals';
import { FETCH_PARAMETERS_FULFILLED } from '../jobs';

const urlBase =
  'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/BuildSystemJob/WebhookJobTrigger?jobId=';

describe('Redux webhook reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle SET_BRANCH', () => {
    expect(reducer(initialState, SET_BRANCH('DUMMY'))).toEqual({
      ...initialState,
      branch: 'DUMMY',
      url: urlBase + '0&branch=DUMMY',
    });
  });

  it('should handle ADD_PARAMETER', () => {
    expect(reducer(initialState, ADD_PARAMETER(dummyParameter))).toEqual({
      ...initialState,
      parameters: [{ ...dummyParameter, value: 'foo' }],
      url: urlBase + '0&DUMMY=foo',
    });
  });

  it('should handle UPDATE_PARAMETER', () => {
    expect(
      reducer(
        { ...initialState, parameters: [dummyParameter, otherParameter] },
        UPDATE_PARAMETER({ name: 'DUMMY', value: 'bar' }),
      ),
    ).toEqual({
      ...initialState,
      parameters: [{ ...dummyParameter, value: 'bar' }, otherParameter],
      url: urlBase + '0&DUMMY=bar&ZZZ=',
    });
  });

  it('should handle REPLACE_PARAMETER', () => {
    const replacementParameter = { ...dummyParameter, name: 'REPLACEMENT' };
    expect(
      reducer(
        { ...initialState, parameters: [dummyParameter, otherParameter] },
        REPLACE_PARAMETER({
          name: 'DUMMY',
          parameter: replacementParameter,
        }),
      ),
    ).toEqual({
      ...initialState,
      parameters: [{ ...replacementParameter, value: 'foo' }, otherParameter],
      url: urlBase + '0&REPLACEMENT=foo&ZZZ=',
    });
  });

  it('should handle REMOVE_PARAMETER', () => {
    expect(
      reducer(
        { ...initialState, parameters: [dummyParameter, otherParameter] },
        REMOVE_PARAMETER('DUMMY'),
      ),
    ).toEqual({
      ...initialState,
      parameters: [otherParameter],
      url: urlBase + '0&ZZZ=',
    });
  });

  it('should handle RESET', () => {
    expect(
      reducer(
        {
          id: 1,
          branch: 'master',
          parameters: [dummyParameter],
          url: 'http://example.com/',
        },
        RESET(),
      ),
    ).toEqual({
      ...initialState,
      id: 1,
    });
  });

  it('should handle SHOW_WEBHOOK_URL_MODAL', () => {
    expect(reducer(initialState, SHOW_WEBHOOK_URL_MODAL(123))).toEqual({
      ...initialState,
      id: 123,
      url: urlBase + 123,
    });
  });

  it('should handle FETCH_PARAMETERS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          parameters: [
            { ...dummyParameter, value: 'XYZ' },
            otherParameter,
            {
              choices: ['A', 'B', 'C'],
              default: 'B',
              description: 'some description',
              name: 'CHOICE1',
              type: 'ChoiceParameterDefinition',
              value: 'C',
            },
            {
              choices: ['A', 'B', 'C'],
              default: 'B',
              description: 'some description',
              name: 'CHOICE2',
              type: 'ChoiceParameterDefinition',
              value: 'C',
            },
          ],
        },
        FETCH_PARAMETERS_FULFILLED([
          dummyParameter,
          {
            choices: ['A', 'B', 'C'],
            default: 'B',
            description: 'some replacement description 1',
            name: 'CHOICE1',
            type: 'ChoiceParameterDefinition',
          },
          {
            choices: ['X', 'Y', 'Z'],
            default: 'Y',
            description: 'some replacement description 2',
            name: 'CHOICE2',
            type: 'ChoiceParameterDefinition',
          },
        ]),
      ),
    ).toEqual({
      ...initialState,
      parameters: [
        { ...dummyParameter, value: 'XYZ' },
        {
          choices: ['A', 'B', 'C'],
          default: 'B',
          description: 'some replacement description 1',
          name: 'CHOICE1',
          type: 'ChoiceParameterDefinition',
          value: 'C',
        },
        {
          choices: ['X', 'Y', 'Z'],
          default: 'Y',
          description: 'some replacement description 2',
          name: 'CHOICE2',
          type: 'ChoiceParameterDefinition',
          value: 'Y',
        },
      ],
      url: urlBase + '0&DUMMY=XYZ&CHOICE1=C&CHOICE2=Y',
    });
  });
});
