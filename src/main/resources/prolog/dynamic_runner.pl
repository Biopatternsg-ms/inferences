:- style_check(-discontiguous).
:- use_module(library(http/json)).
:- consult('{objects_file}').
:- consult('{knowledge_base_file}').

start_role_restrictions(Source, Target) :-
    {start_first_roles},
    {start_second_roles},
    Source \= Target.

start_event_rule(Source, Relation, Target) :-
    event(Source, Relation, Target),
    member(Relation, [association, bind]),
    restricted_obj(Source),
    restricted_obj(Target),
    start_role_restrictions(Source, Target).

end_event_rule(Source, Relation, Target) :-
    event(Source, Relation, Target),
{closing_filter}    member(Relation, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]),
    restricted_obj(Source),
    restricted_obj(Target),
    {end_first_roles},
    {end_second_roles},
    Source \= Target.

intermediate_event_rule(Source, Relation, Target) :-
    event(Source, Relation, Target),
    member(Relation, [association]),
    restricted_obj(Source),
    restricted_obj(Target),
    {intermediate_first_roles},
    {intermediate_second_roles},
    Source \= Target.

special_event_rule(Source, Relation, Target) :-
    event(Source, Relation, Target),
    restricted_obj(Source),
    restricted_obj(Target),
    member(Relation, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

special_end_event_rule(Source, Relation, Target) :-
    event(Source, Relation, Target),
    restricted_obj(Source),
    restricted_obj(Target),
    member(Relation, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

dump_list(File, List) :-
    open(File, write, Stream, [encoding(utf8)]),
    json_write(Stream, List, [width(0)]),
    close(Stream).

run :-
    findall([Source, Relation, Target], start_event_rule(Source, Relation, Target), StartEvents),
    dump_list('{start_events_file}', StartEvents),
    findall([Source, Relation, Target], end_event_rule(Source, Relation, Target), EndEvents),
    dump_list('{end_events_file}', EndEvents),
    findall([Source, Relation, Target], intermediate_event_rule(Source, Relation, Target), IntermediateEvents),
    dump_list('{intermediate_events_file}', IntermediateEvents),
    findall([Source, Relation, Target], special_event_rule(Source, Relation, Target), SpecialEvents),
    dump_list('{special_events_file}', SpecialEvents),
    findall([Source, Relation, Target], special_end_event_rule(Source, Relation, Target), SpecialEndEvents),
    dump_list('{special_end_events_file}', SpecialEndEvents),
    halt.

:- initialization(run, main).
