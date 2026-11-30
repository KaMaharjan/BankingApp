db = db.getSiblingDB("bankingapp");

db.createCollection("accountNotes", {
    validator: {
        $jsonSchema: {
            bsonType: "object",
            title: "Account Note Object Validation",
            required: [ "bankAccountId", "authorId", "note", "timestamp", "tags" ],
            properties: {
                bankAccountId: {
                    bsonType: "long",
                    description: "unique ID for each bank account"
                },
                authorId: {
                    bsonType: "long",
                    description: "unique ID for authoring employee"
                },
                note: {
                    bsonType: "string",
                    description: "note transcribed by authoring employee"
                },
                timestamp: {
                    bsonType: "date",
                    description: "note creation timestamp including date and time"
                },
                transactionId: {
                    bsonType: ["long", "null"],
                    description: "optional value: holds the unique transaction ID or null if no transaction was related"
                },
                tags: {
                    bsonType: "array",
                    description: "array of tags attached to the note, could be empty"
                }
            }
        }
    },
    validationLevel: "strict",
    validationAction: "error"
});

db.accountNotes.createIndex({ tags: 1 });
db.accountNotes.createIndex({ bankAccountId: 1, timestamp: -1 });

db.createCollection("activityLogs", {
    validator: {
        $jsonSchema: {
            bsonType: "object",
            title: "Activity Log Object Validation",
            required: [ "employeeId", "actionType", "bankAccountId", "timestamp", "details" ],
            properties: {
                employeeId: {
                    bsonType: "long",
                    description: "unique ID of the employee who performed the action"
                },
                actionType: {
                    enum: [ "WIRE_TRANSFER", "ACCOUNT_FREEZE", "ACCOUNT_UNFREEZE", "NOTE_CREATE", "ACCOUNT_VIEW" ],
                    description: "must match a name in ActivityLog.ActionType"
                },
                bankAccountId: {
                    bsonType: "long",
                    description: "unique ID of the bank account the action was performed on"
                },
                timestamp: {
                    bsonType: "date",
                    description: "date and time the action was performed"
                },
                details: {
                    bsonType: "string",
                    description: "free-text details about the action"
                }
            }
        }
    },
    validationLevel: "strict",
    validationAction: "error"
});

db.activityLogs.createIndex({ bankAccountId: 1, timestamp: -1 });
db.activityLogs.createIndex({ employeeId: 1, timestamp: -1 });
db.activityLogs.createIndex({ timestamp: 1 });