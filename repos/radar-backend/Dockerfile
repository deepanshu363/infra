# See https://aka.ms/customizecontainer to learn how to customize your debug container and how Visual Studio uses this Dockerfile to build your images for faster debugging.

# This stage is used when running from VS in fast mode (Default for Debug configuration)
FROM mcr.microsoft.com/dotnet/aspnet:8.0 AS base
USER $APP_UID
WORKDIR /app
EXPOSE 8080
EXPOSE 8081

# This stage is used to build and test the service project
FROM mcr.microsoft.com/dotnet/sdk:8.0 AS build
ARG BUILD_CONFIGURATION=Release
WORKDIR /src

# Copy projects and restore
COPY ["RadarBackend/RadarBackend.csproj", "RadarBackend/"]
COPY ["RadarTests/RadarTests.csproj", "RadarTests/"]
RUN dotnet restore "RadarBackend/RadarBackend.csproj"
RUN dotnet restore "RadarTests/RadarTests.csproj"

# Copy everything else and build
COPY . .
WORKDIR /src/RadarBackend
RUN dotnet build "RadarBackend.csproj" -c $BUILD_CONFIGURATION -o /app/build

WORKDIR /src/RadarTests
RUN dotnet add package coverlet.collector
RUN dotnet add package JUnitTestLogger

RUN dotnet test "RadarTests.csproj" \
    -c Release \
    --logger "junit;LogFileName=TestResults.xml" \
    --results-directory ./TestResults \
    /p:CollectCoverage=true \
    /p:CoverletOutputFormat=cobertura \
    /p:CoverletOutput="./coverage.cobertura.xml" \
    /p:VSTestUseMSBuildOutput=false \
    /p:Exclude="[*]*.Migrations.*" \
    /p:ExcludeByAttribute="ExcludeFromCodeCoverage"

# This stage is used to publish the service project to be copied to the final stage
FROM build AS publish
ARG BUILD_CONFIGURATION=Release
WORKDIR /src/RadarBackend
RUN dotnet publish "./RadarBackend.csproj" -c $BUILD_CONFIGURATION -o /app/publish /p:UseAppHost=false
RUN dotnet ef migrations bundle --self-contained --context RadarContext -r linux-x64 -o /efbundle

# This stage is used in production or when running from VS in regular mode (Default when not using the Debug configuration)
FROM base AS final
USER root
RUN echo 'Acquire::http::Proxy "http://proxy.ess.gslb.entsec.com:9090";' > /etc/apt/apt.conf && \
    apt update && \
    apt install -y libldap-2.5-0;
WORKDIR /build
COPY --from=publish /src/api.json .
COPY --from=build /src/RadarTests/coverage.cobertura.xml ./coverage.xml
COPY --from=build /src/RadarTests/TestResults/TestResults.xml .
WORKDIR /app
COPY --from=publish /app/publish .
COPY --from=publish /efbundle .

COPY entrypoint.sh .
RUN chmod +x ./entrypoint.sh

USER $APP_UID
ENTRYPOINT ["./entrypoint.sh"]
