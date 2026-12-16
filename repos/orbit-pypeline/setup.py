#!/usr/bin/env python
# -*- coding: utf-8 -*-

# Always prefer setuptools over distutils
from setuptools import setup, find_packages
import os

DEPENDENCIES = [
    'boto3==1.34.159',
    'bsdiff4==1.2.4',
    'requests==2.31.0',
    'requests-toolbelt==1.0.0',
    'setuptools==75.1.0',
]


def get_version():
    if os.getenv("BUILDVERSION") is not None:
        return os.getenv("BUILDVERSION") + "." + os.getenv("ORBIT_BUILD_NUMBER", "0")
    else:
        raise RuntimeError("Unable to find version string.")


setup(
    name="orbit-pypeline",
    version=get_version(),
    url="https://github.trellix.com/trellix-utilities/orbit-pypeline",
    author="PDS Build",
    author_email="_232643@trellix.com",
    classifiers=[
        "Programming Language :: Python",
    ],
    packages=find_packages(exclude=["tests"]),
    include_package_data=True,
    scripts=[],
    install_requires=DEPENDENCIES,
    python_requires=">=3.9",
    entry_points={
        'console_scripts': [
            'orbit_pypeline=main:main',
        ],
    },
)
