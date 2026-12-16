using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("LDAPConfig")]
public partial class Ldapconfig
{
    [Key]
    public int Id { get; set; }

    [StringLength(10)]
    public string Name { get; set; } = null!;

    [StringLength(50)]
    public string? Server { get; set; }

    public int Port { get; set; }

    [StringLength(70)]
    public string Username { get; set; } = null!;

    [StringLength(60)]
    public string Userstore { get; set; } = null!;

    [StringLength(50)]
    public string Filter { get; set; } = null!;

    public int Priority { get; set; }

    [Column("SSL")]
    public byte Ssl { get; set; }

    public byte Active { get; set; }

    [StringLength(255)]
    public string Credential { get; set; } = null!;

    [InverseProperty("Ldapconfig")]
    public virtual ICollection<LdappropertiesMapping> LdappropertiesMappings { get; set; } = new List<LdappropertiesMapping>();
}
