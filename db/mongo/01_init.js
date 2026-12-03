db = db.getSiblingDB("bankingapp");

db.createCollection("accountNotes", {
    validator: {
        $jsonSchema: {
            bsonType: "object",
            title: "Account Note Object Validation",
            required: [ "_id", "bankAccountId", "authorId", "note", "timestamp", "tags" ],
            properties: {
                _id: {
                    bsonType: "string",
                    description: "client-generated UUID string"
                },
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
                    minItems: 1,
                    uniqueItems: true,
                    items: { bsonType: "string" },
                    description: "normalized tags attached to the note, at least one"
                },
                correctsNoteId: {
                    bsonType: ["string", "null"],
                    description: "optional value: _id of the earlier note this note corrects (notes are append-only)"
                }
            }
        }
    },
    validationLevel: "strict",
    validationAction: "error"
});

db.accountNotes.createIndex({ tags: 1 });
db.accountNotes.createIndex({ bankAccountId: 1, timestamp: -1 });
db.accountNotes.createIndex({ authorId: 1, timestamp: -1 });
// only correction notes have correctsNoteId set, so a partial index stays small
db.accountNotes.createIndex(
    { correctsNoteId: 1 },
    { partialFilterExpression: { correctsNoteId: { $type: "string" } } }
);

db.createCollection("activityLogs", {
    validator: {
        $jsonSchema: {
            bsonType: "object",
            title: "Activity Log Object Validation",
            required: [ "_id", "employeeId", "actionType", "timestamp", "details" ],
            properties: {
                _id: {
                    bsonType: "string",
                    description: "client-generated UUID string"
                },
                employeeId: {
                    bsonType: "long",
                    description: "unique ID of the employee who performed the action"
                },
                actionType: {
                    enum: [ "WIRE_TRANSFER", "ACCOUNT_FREEZE", "ACCOUNT_UNFREEZE", "NOTE_CREATE", "ACCOUNT_VIEW" ],
                    description: "must match a name in ActivityLog.ActionType"
                },
                bankAccountId: {
                    bsonType: ["long", "null"],
                    description: "optional: ID of the bank account the action was performed on"
                },
                customerId: {
                    bsonType: ["long", "null"],
                    description: "optional: ID of the customer the action was performed on"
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
db.activityLogs.createIndex({ customerId: 1, timestamp: -1 });
db.activityLogs.createIndex({ employeeId: 1, timestamp: -1 });
db.activityLogs.createIndex({ timestamp: 1 });