using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;
using RadarBackend.Models.Output.Membership;

namespace RadarBackend.Mocks
{
    public class UserMocks
    {
        public static UserModel GetModel(int id = 1401) =>
            new UserModel(
                $"test user name {id}",
                $"test user email {id}",
                $"test user wwid {id}",
                $"test user cost center {id}",
                $"test user business group {id}",
                $"test user business unit {id}"
            );

        public static User GetUser(int id = 1401, string? password = null, bool has_login = true, bool is_service_account = false) =>
            new User
            {
                Id = id,
                Username = $"test user name {id}",
                Email = $"test user email {id}",
                BuildSystemLogin = has_login ? $"test user login {id}" : null,
                LastLogin = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                Password = password,
                Wwid = $"test user wwid {id}",
                CostCenter = $"test cost center {id}",
                BusinessGroup = $"test business group {id}",
                BusinessUnit = $"test business unit {id}",
                IsServiceAccount = is_service_account,
                Active = true,
            };

        public static IEnumerable<User> GetUsers() => [GetUser(1401, "123456"), GetUser(1402), GetUser(1403)];

        public static Group GetGroup(int id = 2001, bool restricted = true) =>
            new Group
            {
                Id = id,
                Name = $"test user group name {id}",
                IsRestricted = restricted,
                CreatedBy = 1401,
                CreatedOn = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                UpdatedBy = 1401,
                UpdatedOn = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
            };

        public static IEnumerable<Group> GetGroups() => [GetGroup(2001), GetGroup(2002, false), GetGroup(2003, false)];

        public static FlatGroup GetFlatUserGroup() =>
            new FlatGroup
            {
                Group = GetGroup(),
                Users = GetUsers(),
                Permissions = new List<string> { "test permission one", "test permission two" },
            };

        public static ProductGroup GetProductGroup(int id = 2101, bool restricted = true) =>
            new ProductGroup
            {
                Id = id,
                Name = $"test product group name {id}",
                IsRestricted = restricted,
                CreatedBy = 1401,
                CreatedOn = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                UpdatedBy = 1401,
                UpdatedOn = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
            };

        public static IEnumerable<FlatProductUser> GetFlatProductUsers() =>
            new List<FlatProductUser>
            {
                new FlatProductUser { Group = GetProductGroup(), User = GetUser() },
            };

        public static IEnumerable<ProductUserDto> GetProductUserDtos() =>
            new List<ProductUserDto>
            {
                new ProductUserDto
                {
                    id = 1401,
                    name = "test user name 1401",
                    email = "test user email 1401",
                    buildSystemLogin = "test user login 1401",
                    type = "LDAP",
                    group = new ProductGroupDto
                    {
                        id = 2101,
                        name = "test product group name 2101",
                        restricted = true,
                    },
                },
            };

        public static IEnumerable<FlatGroupCount> GetFlatUserGroupCounts() =>
            new List<FlatGroupCount>
            {
                new FlatGroupCount
                {
                    Group = GetGroup(),
                    Permissions = 2,
                    Users = 3,
                },
            };

        public static FlatProductGroup GetFlatProductGroup() =>
            new FlatProductGroup
            {
                Group = GetProductGroup(),
                Permissions = new List<string> { "test permission one", "test permission two" },
            };

        public static IEnumerable<FlatProductGroupCount> GetFlatProductGroupCounts() =>
            new List<FlatProductGroupCount>
            {
                new FlatProductGroupCount { Group = GetProductGroup(), Permissions = 2 },
            };

        public static UserDto GetUserDto(int id = 1401, bool ldap = true) =>
            new UserDto
            {
                id = id,
                name = $"test user name {id}",
                email = $"test user email {id}",
                buildSystemLogin = $"test user login {id}",
                lastLogin = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                type = ldap ? "LDAP" : "Radar",
                active = true,
            };

        public static IEnumerable<UserDto> GetUserDtos() =>
            new List<UserDto> { GetUserDto(1401, false), GetUserDto(1402), GetUserDto(1403) };

        public static GroupDto GetUserGroupDto(int id = 2001, bool restricted = true) =>
            new GroupDto
            {
                id = id,
                name = $"test user group name {id}",
                permissions = new List<string> { "test permission one", "test permission two" },
                restricted = restricted,
                users = GetUserDtos(),
            };

        public static ProductGroupDto GetProductGroupDto(int id = 2101, bool restricted = true) =>
            new ProductGroupDto
            {
                id = id,
                name = $"test product group name {id}",
                permissions = new List<string> { "test permission one", "test permission two" },
                restricted = restricted,
            };

        public static GroupCountsDto GetGroupCountsDto() =>
            new GroupCountsDto
            {
                ProductGroups = new List<ProductGroupCountDto>
                {
                    new ProductGroupCountDto
                    {
                        id = 2101,
                        name = "test product group name 2101",
                        permissions = 2,
                        restricted = true,
                    },
                },
                UserGroups = new List<GroupCountDto>
                {
                    new GroupCountDto
                    {
                        id = 2001,
                        name = "test user group name 2001",
                        permissions = 2,
                        restricted = true,
                        users = 3,
                    },
                },
            };

        public static IEnumerable<GroupPermission> GetGroupPermissions() =>
            [
                new GroupPermission
                {
                    Id = 2201,
                    GroupId = 2001,
                    Permission = "test permission one",
                    GrantedBy = 1401,
                },
                new GroupPermission
                {
                    Id = 2202,
                    GroupId = 2001,
                    Permission = "test permission two",
                    GrantedBy = 1401,
                },
                new GroupPermission
                {
                    Id = 2203,
                    GroupId = 2002,
                    Permission = "test permission one",
                    GrantedBy = 1401,
                },
                new GroupPermission
                {
                    Id = 2204,
                    GroupId = 2003,
                    Permission = "test permission two",
                    GrantedBy = 1401,
                },
            ];

        public static IEnumerable<GroupUser> GetGroupUsers() =>
            [
                new GroupUser
                {
                    Id = 2301,
                    UserId = 1401,
                    GroupId = 2001,
                    GrantedBy = 1401,
                },
                new GroupUser
                {
                    Id = 2302,
                    UserId = 1401,
                    GroupId = 2002,
                    GrantedBy = 1401,
                },
                new GroupUser
                {
                    Id = 2303,
                    UserId = 1402,
                    GroupId = 2002,
                    GrantedBy = 1401,
                },
                new GroupUser
                {
                    Id = 2304,
                    UserId = 1403,
                    GroupId = 2003,
                    GrantedBy = 1401,
                },
            ];

        public static IEnumerable<ProductGroup> GetProductGroups() =>
            [GetProductGroup(2101), GetProductGroup(2102, false), GetProductGroup(2103, false)];

        public static IEnumerable<ProductGroupPermission> GetProductGroupPermissions() =>
            [
                new ProductGroupPermission
                {
                    Id = 2401,
                    ProductGroupId = 2101,
                    Permission = "test permission one",
                    GrantedBy = 1401,
                },
                new ProductGroupPermission
                {
                    Id = 2402,
                    ProductGroupId = 2101,
                    Permission = "test permission two",
                    GrantedBy = 1401,
                },
                new ProductGroupPermission
                {
                    Id = 2403,
                    ProductGroupId = 2102,
                    Permission = "test permission one",
                    GrantedBy = 1401,
                },
                new ProductGroupPermission
                {
                    Id = 2404,
                    ProductGroupId = 2103,
                    Permission = "test permission two",
                    GrantedBy = 1401,
                },
            ];

        public static IEnumerable<ProductGroupUser> GetProductUsers() =>
            [
                new ProductGroupUser
                {
                    Id = 2501,
                    ProductId = 1501,
                    UserId = 1401,
                    GrantedBy = 1401,
                    ProductGroupId = 2101,
                },
                new ProductGroupUser
                {
                    Id = 2502,
                    ProductId = 1501,
                    UserId = 1402,
                    GrantedBy = 1401,
                    ProductGroupId = 2101,
                },
                new ProductGroupUser
                {
                    Id = 2503,
                    ProductId = 1502,
                    UserId = 1403,
                    GrantedBy = 1401,
                    ProductGroupId = 2102,
                },
                new ProductGroupUser
                {
                    Id = 2504,
                    ProductId = 1503,
                    UserId = 1403,
                    GrantedBy = 1401,
                    ProductGroupId = 2103,
                },
            ];
    }
}
