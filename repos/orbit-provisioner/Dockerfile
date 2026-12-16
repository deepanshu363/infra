# Base stage for runtime
FROM mcr.microsoft.com/dotnet/aspnet:8.0 AS base
WORKDIR /app

# Build stage
FROM mcr.microsoft.com/dotnet/sdk:8.0 AS build
ARG BUILD_CONFIGURATION=Release
WORKDIR /src
COPY ["Provisioner/Provisioner.csproj", "Provisioner/"]
COPY ["ProvisionerTests/ProvisionerTests.csproj", "ProvisionerTests/"]
RUN dotnet restore "./Provisioner/Provisioner.csproj"
RUN dotnet restore "./ProvisionerTests/ProvisionerTests.csproj"
COPY . .
WORKDIR /src/Provisioner
RUN dotnet build "./Provisioner.csproj" -c $BUILD_CONFIGURATION -o /app/build

# Test stage
FROM build AS test
WORKDIR /src/ProvisionerTests
RUN dotnet test "ProvisionerTests.csproj"

# Publish stage
FROM test AS publish
WORKDIR /src/Provisioner
ARG BUILD_CONFIGURATION=Release
RUN dotnet publish "./Provisioner.csproj" -c $BUILD_CONFIGURATION -o /app/publish /p:UseAppHost=false

# Final stage
FROM base AS final
WORKDIR /app

USER app
COPY --from=publish /app/publish .
ENTRYPOINT ["dotnet", "Provisioner.dll"]
